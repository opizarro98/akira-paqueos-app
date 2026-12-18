# Modelo de datos

La fuente de verdad del esquema son las migraciones en
[`backend/src/main/resources/db/migration`](../backend/src/main/resources/db/migration).
El diagrama muestra las relaciones y los campos principales (omite los campos de auditoría:
`creado_en`, `creado_por`, `actualizado_en`, `actualizado_por`, `version`).

## Diagrama entidad-relación

```mermaid
erDiagram
    empresas ||--o{ parqueaderos : tiene
    empresas ||--o{ clientes : registra
    parqueaderos ||--|| parqueaderos_configuracion : configura
    parqueaderos ||--o{ secuencias : numera
    parqueaderos ||--o{ espacios_parqueadero : contiene
    parqueaderos ||--o{ tarifas : define
    parqueaderos ||--o{ tickets : emite
    parqueaderos ||--o{ cajas : opera
    parqueaderos ||--o{ configuraciones : parametriza
    parqueaderos ||--o{ descuentos : ofrece

    usuarios ||--o{ usuario_roles : recibe
    roles ||--o{ usuario_roles : asignado
    parqueaderos ||--o{ usuario_roles : "alcance"
    roles ||--o{ rol_permisos : agrupa
    permisos ||--o{ rol_permisos : incluido
    usuarios ||--o{ sesiones_usuario : abre
    usuarios ||--o{ password_reset_tokens : solicita

    tipos_vehiculo ||--o{ tarifas : aplica
    tarifas ||--|{ tarifa_detalles : "reglas"
    tipos_vehiculo ||--o{ tickets : clasifica
    tarifas ||--o{ tickets : vigente
    tickets ||--|| tickets_tarifas_snapshot : congela
    espacios_parqueadero |o--o{ tickets : ocupa
    clientes |o--o{ tickets : asociado
    usuarios ||--o{ tickets : registra

    tickets ||--o{ pagos : "se paga"
    cajas ||--o{ pagos : recauda
    descuentos |o--o{ pagos : aplica
    pagos ||--|{ pagos_detalles : desglosa
    metodos_pago ||--o{ pagos_detalles : usa

    usuarios ||--o{ cajas : "cajero"
    cajas ||--o{ cajas_movimientos : registra
    pagos |o--o{ cajas_movimientos : origina
    metodos_pago ||--o{ cajas_movimientos : medio
    cajas ||--o| cajas_cierres : "se cierra"

    usuarios |o--o{ auditoria : ejecuta
    parqueaderos |o--o{ auditoria : afecta

    empresas { bigint id PK; varchar ruc UK; varchar razon_social; boolean activo }
    parqueaderos { bigint id PK; bigint empresa_id FK; varchar codigo; int capacidad_total; int espacios_disponibles; varchar zona_horaria }
    parqueaderos_configuracion { bigint parqueadero_id PK,FK; boolean abierto_24h; time hora_apertura; smallint ticket_ancho_mm; varchar prefijo_ticket }
    secuencias { bigint parqueadero_id PK,FK; varchar tipo PK; bigint ultimo_valor }
    usuarios { bigint id PK; varchar username UK; varchar email UK; varchar password_hash; boolean activo; boolean bloqueado }
    roles { bigint id PK; varchar codigo UK; varchar alcance }
    permisos { bigint id PK; varchar codigo UK; varchar modulo }
    rol_permisos { bigint rol_id PK,FK; bigint permiso_id PK,FK }
    usuario_roles { bigint id PK; bigint usuario_id FK; bigint rol_id FK; bigint parqueadero_id FK }
    sesiones_usuario { bigint id PK; bigint usuario_id FK; varchar refresh_token_hash UK; timestamptz expira_en; timestamptz revocado_en }
    password_reset_tokens { bigint id PK; bigint usuario_id FK; varchar token_hash UK; timestamptz expira_en }
    tipos_vehiculo { bigint id PK; varchar codigo UK; varchar nombre }
    metodos_pago { bigint id PK; varchar codigo UK; varchar categoria; boolean requiere_referencia }
    configuraciones { bigint id PK; bigint parqueadero_id FK; varchar clave; text valor }
    espacios_parqueadero { bigint id PK; bigint parqueadero_id FK; varchar codigo; varchar estado }
    clientes { bigint id PK; bigint empresa_id FK; varchar identificacion; varchar nombres }
    tarifas { bigint id PK; bigint parqueadero_id FK; bigint tipo_vehiculo_id FK; int tolerancia_minutos; numeric valor_minimo; numeric tope_diario; timestamptz vigente_desde; timestamptz vigente_hasta }
    tarifa_detalles { bigint id PK; bigint tarifa_id FK; varchar tipo_regla; int minutos_desde; int minutos_hasta; int unidad_minutos; numeric valor_unidad; varchar redondeo }
    tickets { bigint id PK; bigint parqueadero_id FK; varchar numero; uuid codigo_qr UK; varchar placa; varchar estado; timestamptz fecha_ingreso; timestamptz fecha_salida; numeric valor_total }
    tickets_tarifas_snapshot { bigint ticket_id PK,FK; bigint tarifa_id FK; jsonb detalles }
    descuentos { bigint id PK; varchar codigo; varchar tipo; numeric valor }
    cajas { bigint id PK; bigint parqueadero_id FK; bigint usuario_id FK; varchar estado; numeric monto_inicial }
    pagos { bigint id PK; bigint ticket_id FK; bigint caja_id FK; varchar idempotency_key UK; numeric subtotal; numeric total; varchar estado }
    pagos_detalles { bigint id PK; bigint pago_id FK; bigint metodo_pago_id FK; numeric monto; numeric monto_recibido; numeric vuelto }
    cajas_movimientos { bigint id PK; bigint caja_id FK; varchar tipo; varchar naturaleza; numeric monto; bigint pago_id FK }
    cajas_cierres { bigint id PK; bigint caja_id FK,UK; numeric saldo_esperado; numeric saldo_declarado; numeric diferencia }
    auditoria { bigint id PK; timestamptz fecha; bigint usuario_id FK; varchar operacion; varchar entidad; jsonb valores_anteriores; jsonb valores_nuevos; varchar ip }
```

## Reglas de negocio garantizadas por la base de datos

| Regla | Mecanismo |
|---|---|
| Una placa no puede tener dos tickets activos en el mismo parqueadero | `uq_tickets_placa_activa` (índice único parcial) |
| Número de ticket único | `uq_tickets_numero (parqueadero_id, numero)`; el QR es UUID único global |
| Un espacio no puede tener dos tickets activos | `uq_tickets_espacio_activo` |
| Las tarifas activas de un mismo parqueadero y tipo de vehículo no se solapan en el tiempo | `ex_tarifas_vigencia` (EXCLUDE con `btree_gist`) |
| Un cambio de tarifa no afecta tickets existentes | `tickets_tarifas_snapshot` (inmutable) |
| No se registra dos veces el mismo pago | `uq_pagos_idempotency` + `uq_pagos_ticket_confirmado` |
| total = subtotal − descuento; vuelto = recibido − monto | CHECK en `pagos` y `pagos_detalles` |
| Un cajero no puede tener dos cajas abiertas en el mismo parqueadero | `uq_cajas_abierta_usuario` |
| No se cierra caja sin arqueo | `cajas_cierres.saldo_declarado NOT NULL`, `diferencia = declarado − esperado` |
| Los ajustes e ingresos manuales requieren autorización | `ck_cmov_ajuste` (`autorizado_por` obligatorio) |
| Los cobros quedan vinculados a un pago | `ck_cmov_cobro` |
| Un movimiento se revierte una sola vez | `uq_cmov_reverso` |
| No se eliminan registros financieros | Triggers `*_no_delete` en tickets, pagos, cajas, movimientos, cierres y detalles |
| La auditoría no se modifica | Triggers `tg_auditoria_no_update` y `tg_auditoria_no_delete` |
| Toda anulación registra quién, cuándo y por qué | `ck_tickets_anulacion`, `ck_pagos_anulacion` |

## Ejemplos de reglas tarifarias (`tarifa_detalles`)

| Caso | tipo_regla | desde | hasta | unidad | valor | redondeo |
|---|---|---|---|---|---|---|
| $1.00 por hora o fracción | TRAMO | 0 | — | 60 | 1.00 | ARRIBA |
| $0.50 por cada media hora | TRAMO | 0 | — | 30 | 0.50 | ARRIBA |
| Primera hora $1.00, luego $0.25 por cada 15 min | TRAMO / TRAMO | 0 / 60 | 60 / — | 60 / 15 | 1.00 / 0.25 | ARRIBA |
| Tarifa nocturna $3.00 fija (20:00–06:00) | NOCTURNA | 0 | — | 600 | 3.00 | ARRIBA |
| Día completo $8.00 | DIARIA | 0 | — | 1440 | 8.00 | ARRIBA |

Los campos `tolerancia_minutos`, `valor_minimo` y `tope_diario` de la cabecera `tarifas` completan el cálculo. El motor se implementa en la Fase 4.
