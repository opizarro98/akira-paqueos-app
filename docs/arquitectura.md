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
| Concurrencia | `@Version` (bloqueo optimista) y secuencias por parqueadero con bloqueo de fila |
| Inmutabilidad | Triggers que impiden borrar o modificar auditoría, movimientos de caja, detalles de pago, cierres y snapshots. Los errores se corrigen con movimientos de `REVERSO` |
| Fechas y dinero | `TIMESTAMPTZ` (JVM en UTC; la zona horaria de presentación es la del parqueadero) y `NUMERIC(12,2)` / `BigDecimal` |
