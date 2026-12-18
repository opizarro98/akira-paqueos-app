# Arquitectura

## Vista de despliegue

```mermaid
flowchart LR
    U[Navegador<br/>operador / cajero / admin] -->|HTTP :8280| N

    subgraph Docker Compose
        N[frontend<br/>Nginx + Angular SPA]
        B[backend<br/>Spring Boot 4 · Java 21]
        P[(postgres<br/>PostgreSQL 17)]
        M[mailpit<br/>SMTP de desarrollo]
    end

    N -->|/api/*, /swagger-ui| B
    B -->|JDBC + Flyway| P
    B -->|SMTP| M
    I[Impresora térmica<br/>58/80 mm] -.->|window.print| U
```

- El navegador solo habla con **Nginx** (mismo origen). Nginx sirve la SPA y reenvía `/api` al backend, así que en producción no hace falta CORS.
- En desarrollo (`ng serve`) el front llama directo al backend con la URL de `src/environments/environment.development.ts` (`http://localhost:8180/api`). Por eso el backend permite ese origen por CORS.
- **Toda** la lógica de negocio (cálculo de tarifas, hora de ingreso, numeración) vive en el backend. El frontend solo muestra datos.

## Backend: capas organizadas por módulo

```
com.akira.parqueos
├── config/            Seguridad, OpenAPI, CORS, auditoría JPA
├── common/            Excepciones globales, respuestas paginadas, utilidades
│   └── web/
├── auth/              Login, JWT, refresh, recuperación de contraseña, sesiones
├── usuario/           Usuarios, roles, permisos
├── empresa/           Empresas
├── parqueadero/       Parqueaderos, configuración, espacios, secuencias
├── catalogo/          Tipos de vehículo, métodos de pago, configuraciones
├── tarifa/            Tarifas, reglas y motor de cálculo
├── ticket/            Ingreso, salida, monitor de vehículos, snapshot de tarifa
├── pago/              Cobros, comprobantes, descuentos, idempotencia
├── caja/              Apertura, movimientos, arqueo y cierre
├── cliente/           Clientes
├── dashboard/         Indicadores y gráficos
├── reporte/           Reportes y exportación (Excel, PDF, CSV)
└── auditoria/         Registro de operaciones
```

Cada módulo se divide en `domain/` (entidades y enums), `repository/`, `service/`, `dto/` (records con su método `de(...)` de mapeo) y `web/` (controladores). La lógica de negocio vive en los servicios.

El paquete `seguridad/` contiene el filtro JWT, el `UsuarioAutenticado` (permisos por parqueadero) y `ContextoSeguridad`.

## Modelo de autorización

1. **Permiso** (`TICKET_INGRESAR`, `CAJA_OPERAR`...): una acción concreta.
2. **Rol**: un conjunto de permisos. Su alcance es `GLOBAL` (SUPER_ADMIN) o `PARQUEADERO`.
3. **Asignación** (`usuario_roles`): un rol de un usuario en un parqueadero concreto, o global.

Cada petición pasa dos controles:

- `@PreAuthorize("hasAuthority('X')")` en el controlador. Si llega `X-Parqueadero-Id`, las autoridades son las de ese parqueadero. Si no, son la unión de todos los parqueaderos del usuario.
- `ContextoSeguridad.requierePermisoEn(parqueaderoId, X)` en el servicio, sobre el parqueadero **concreto** del recurso. Esto impide que un administrador de P1 opere sobre P2.

Las operaciones sobre recursos compartidos (crear parqueaderos, definir roles, catálogos globales, descuentos globales) exigen el permiso con **alcance global** (`requierePermisoGlobal`).

## Sesiones

- El login devuelve un **access token** JWT de 30 min y un **refresh token** opaco de 7 días. En la BD solo se guarda el SHA-256 del refresh token.
- El JWT lleva el id de sesión (`sid`). En cada petición se verifica que la sesión siga activa y el usuario habilitado, así que el logout, un bloqueo o un cambio de roles invalidan el token al instante.
- Cada `/refresh` rota el refresh token: el anterior deja de servir.
- Tras N intentos fallidos (parámetro `seguridad.max_intentos_login`, por defecto 5) el usuario se bloquea.

## Ciclo de un ticket

```mermaid
stateDiagram-v2
    [*] --> ACTIVO: ingreso (copia de la tarifa, ocupa espacio)
    ACTIVO --> FINALIZADO: salida sin valor (tolerancia)
    ACTIVO --> FINALIZADO: pago confirmado en una caja abierta
    ACTIVO --> FINALIZADO: salida autorizada sin cobro (TICKET_SALIDA_ESPECIAL, auditada)
    ACTIVO --> ANULADO: anulación con motivo (TICKET_ANULAR, auditada)
```

- **Ingreso**: valida placa (sin otro ticket dentro), tipo de vehículo, horario de atención y tarifa vigente.
  La disponibilidad se descuenta con un `UPDATE ... WHERE espacios_disponibles > 0` atómico, así que dos ingresos simultáneos no pueden superar la capacidad.
  Si el parqueadero tiene espacios definidos, se asigna uno libre (primero los exclusivos del tipo y luego los generales).
- **Número**: `prefijo-000123`, a partir de la secuencia por parqueadero. El QR contiene el UUID del ticket (`codigo_qr`).
- **Salida**: el valor se calcula siempre en el servidor y a su hora. Un ticket con valor pendiente no puede finalizar sin pago.

## Cobro y caja

```mermaid
sequenceDiagram
    participant C as Cajero (Angular)
    participant P as PagoService
    participant T as Ticket (fila bloqueada)
    participant K as Caja (fila bloqueada)
    C->>P: POST /api/pagos {ticketId, formas de pago, idempotencyKey}
    P->>P: ¿clave ya usada? → devuelve el mismo comprobante
    P->>T: SELECT ... FOR UPDATE, debe estar ACTIVO
    P->>K: caja ABIERTA del cajero, SELECT ... FOR UPDATE
    P->>P: recalcula con la copia de la tarifa; suma de formas = total
    P->>K: pago + detalles + un INGRESO_COBRO por forma de pago
    P->>T: FINALIZADO, fecha de salida, libera el espacio
    P-->>C: comprobante (número C-000123, vuelto)
```

- **Un solo cobro por ticket**: bloqueo de la fila del ticket, índice único parcial de un pago confirmado por ticket y clave de idempotencia. Si el cliente reintenta (doble clic, red lenta), recibe el mismo comprobante.
- **Total**: el frontend muestra el cálculo, pero el servidor lo repite al cobrar. Si la hora cambió de fracción y el total ya no coincide, responde `MONTO_NO_COINCIDE` y la pantalla se actualiza.
- **Efectivo**: se registra lo recibido y el vuelto (`recibido - monto`). Solo el monto aplicado entra a la caja. Tarjeta y transferencia exigen referencia si el método lo indica.
- **Saldo esperado** = monto inicial + movimientos en efectivo (cobros, ingresos manuales, ajustes) − egresos, gastos y retiros. Tarjetas y transferencias se informan aparte porque no están en el cajón. Un `REVERSO` cuenta en la categoría del movimiento que revierte.
- **Movimientos**: egresos, retiros y gastos (permiso `CAJA_MOVIMIENTO`) no pueden dejar el efectivo en negativo. Ingresos manuales, ajustes y reversos requieren `CAJA_AJUSTE_AUTORIZAR`. Los cobros no se revierten a mano: se anula el pago.
- **Anulación de pago** (`PAGO_ANULAR`): solo mientras la caja está abierta. Revierte los ingresos del pago (devolución) y deja una nota en el ticket, que sigue finalizado porque el vehículo ya salió.
- **Cierre**: el arqueo es obligatorio (total contado, opcionalmente por denominación, que debe sumar lo declarado). Con diferencia hay que explicarla. Si supera `caja.diferencia_tolerada`, la autoriza un usuario con `CAJA_SUPERVISAR`. Un supervisor también puede cerrar la caja de otro cajero.
- **Autorización de supervisor**: si el usuario no tiene el permiso, la operación acepta `autorizacion: {usuario, password}` de otro usuario que sí lo tenga en ese parqueadero (`AutorizacionService`). El autorizante queda en `autorizado_por` / `supervisado_por` / `descuento_autorizado_por` y en la auditoría.

## Motor de tarifas

`CalculadoraTarifa` es una clase pura: no accede a la base de datos y trabaja solo con la copia de reglas guardada en el ticket.

1. **Permanencia** en minutos completos. Si no supera la tolerancia (cuando es mayor que 0), no se cobra. Fuera de la tolerancia, una permanencia de 0 minutos cuenta como la primera fracción.
2. **Franjas horarias**: cada minuto se asigna a una regla `ESPECIAL` (horario y días opcionales) o `NOCTURNA`; la especial tiene prioridad. Una franja que cruza la medianoche pertenece al día en que empezó. Los minutos de una franja se cobran en unidades (`minutos / unidad`), redondeadas según la regla.
3. **Permanencia base** (los minutos que no caen en una franja): se cobra con los `TRAMO`s consecutivos desde el minuto 0. Si el último tramo tiene fin, los minutos posteriores usan su misma regla. Con una regla `DIARIA`, cada bloque completo cuesta su valor y el resto se cobra por tramos sin superar el valor de un día.
4. **Redondeo**: `ARRIBA` (hora o fracción), `ABAJO` (solo unidades completas) o `PROPORCIONAL`.
5. Se aplica la **tarifa mínima** y después el **tope** por cada bloque de 24 h iniciado.
6. **Descuentos**: porcentaje, monto fijo (nunca mayor que el subtotal) o minutos gratis (se recalcula con la entrada desplazada).

Ejemplo de la especificación: $1,00 por hora o fracción, de 10:00 a 12:30 → 150 min → 3 unidades → **$3,00**.

## Decisiones clave

| Tema | Decisión |
|---|---|
| Versión | Spring Boot 4.2 (la línea 3.x ya no tiene soporte OSS) y Angular 22. Usa Jackson 3, con `fail-on-null-for-primitives` desactivado |
| Esquema | Flyway (`db/migration`). Hibernate solo valida (`ddl-auto: validate`) |
| Autenticación | JWT de acceso corto (30 min) y refresh token rotativo guardado como hash en `sesiones_usuario` |
| Autorización | Permisos granulares (`TICKET_INGRESAR`, `CAJA_OPERAR`…) agrupados en roles. Los roles se asignan **por parqueadero** (`usuario_roles.parqueadero_id`) |
| Multi-parqueadero | Header `X-Parqueadero-Id`, validado en cada petición contra las asignaciones del usuario. Toda consulta filtra por `parqueadero_id` |
| Tarifas | Reglas en datos (`tarifa_detalles`), no en código. Al ingresar se copian en `tickets_tarifas_snapshot` (JSONB inmutable) |
| Placa duplicada | Índice único parcial `(parqueadero_id, placa) WHERE estado='ACTIVO'` |
| Doble cobro | `Idempotency-Key` único en `pagos` + índice único parcial de un pago confirmado por ticket |
| Concurrencia | `@Version` (bloqueo optimista), secuencias por parqueadero con bloqueo de fila y `SELECT ... FOR UPDATE` del ticket y de la caja al cobrar, mover dinero o cerrar |
| Inmutabilidad | Triggers que impiden borrar o modificar auditoría, movimientos de caja, detalles de pago, cierres y snapshots. Los errores se corrigen con movimientos de `REVERSO` |
| Fechas y dinero | `TIMESTAMPTZ` (JVM en UTC; la zona horaria de presentación es la del parqueadero) y `NUMERIC(12,2)` / `BigDecimal` |
