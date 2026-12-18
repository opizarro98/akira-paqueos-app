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
- En desarrollo (`npm start`), el proxy de Angular (`proxy.conf.json`) cumple la misma función.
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

Cada módulo sigue `controller → service → repository`, con `dto/`, `entity/` y `mapper/` propios. Los controladores no acceden a los repositorios directamente.

## Decisiones clave

| Tema | Decisión |
|---|---|
| Versión | Spring Boot 4.2 (la línea 3.x ya no tiene soporte OSS) y Angular 22 |
| Esquema | Flyway (`db/migration`). Hibernate solo valida (`ddl-auto: validate`) |
| Autenticación | JWT de acceso corto (30 min) y refresh token rotativo guardado como hash en `sesiones_usuario` |
| Autorización | Permisos granulares (`TICKET_INGRESAR`, `CAJA_OPERAR`…) agrupados en roles. Los roles se asignan **por parqueadero** (`usuario_roles.parqueadero_id`) |
| Multi-parqueadero | Header `X-Parqueadero-Id`, validado en cada petición contra las asignaciones del usuario. Toda consulta filtra por `parqueadero_id` |
| Tarifas | Reglas en datos (`tarifa_detalles`), no en código. Al ingresar se copian en `tickets_tarifas_snapshot` (JSONB inmutable) |
| Placa duplicada | Índice único parcial `(parqueadero_id, placa) WHERE estado='ACTIVO'` |
| Doble cobro | `Idempotency-Key` único en `pagos` + índice único parcial de un pago confirmado por ticket |
| Concurrencia | `@Version` (bloqueo optimista) y secuencias por parqueadero con bloqueo de fila |
| Inmutabilidad | Triggers que impiden borrar o modificar auditoría, movimientos de caja, detalles de pago, cierres y snapshots. Los errores se corrigen con movimientos de `REVERSO` |
| Fechas y dinero | `TIMESTAMPTZ` (JVM en UTC; la zona horaria de presentación es la del parqueadero) y `NUMERIC(12,2)` / `BigDecimal` |
