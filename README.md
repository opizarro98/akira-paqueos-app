# Akira Parqueos

Sistema web para administrar y operar parqueaderos: ingreso y salida de vehículos, tickets, tarifas configurables, cobros, cajas, reportes y auditoría. Soporta varios parqueaderos.

| Componente | Tecnología | Carpeta |
|---|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security, JPA, Flyway | [`backend/`](backend) |
| Frontend | Angular 22, Angular Material | [`frontend/`](frontend) |
| Base de datos | PostgreSQL 17 | contenedor `postgres` |
| Infraestructura | Docker Compose, Nginx | [`docker-compose.yml`](docker-compose.yml) |

Documentación: [arquitectura](docs/arquitectura.md) · [modelo de datos](docs/modelo-datos.md)

## Inicio rápido (todo en Docker)

Requisito: Docker con Compose v2.

```bash
cp .env.example .env
# Edite .env: DB_PASSWORD, ADMIN_PASSWORD y JWT_SECRET (openssl rand -base64 48)
docker compose --profile dev up -d --build
```

| Servicio | URL |
|---|---|
| Aplicación | http://localhost:8280 |
| Swagger UI | http://localhost:8280/swagger-ui.html |
| API directa | http://localhost:8180/api |
| Salud del backend | http://localhost:8180/actuator/health |
| Mailpit (correos de desarrollo) | http://localhost:8025 |
| PostgreSQL | `localhost:5433` |

**Primer ingreso:** usuario `ADMIN_USERNAME` (por defecto `admin`) con la contraseña `ADMIN_PASSWORD` de su `.env`. El backend crea este SUPER_ADMIN al arrancar, si todavía no existe ninguno.

El perfil `dev` agrega Mailpit. Sin `--profile dev` se levantan solo postgres, backend y frontend.

Comandos útiles:

```bash
docker compose logs -f backend      # ver logs
docker compose down                 # detener
docker compose down -v              # detener y BORRAR los datos de la base
```

## Desarrollo local

Lo más cómodo es levantar solo la base de datos en Docker y ejecutar back y front en local:

```bash
docker compose up -d postgres
```

**Backend** (requiere el JDK 21; con solo el JRE no compila):

```bash
cd backend
./mvnw spring-boot:run
```

No hace falta exportar variables. El backend lee el `.env` de la raíz del repositorio, tanto si se arranca desde la raíz como desde `backend/` (también desde el IDE). Arma la URL de la base con `DB_PORT` y `DB_NAME` y toma `DB_PASSWORD`, `JWT_SECRET` y `ADMIN_PASSWORD`. Una variable de entorno definida en la terminal o en el IDE tiene prioridad sobre el `.env`. En Docker el archivo no se usa. Para que funcione el correo en local, ponga `MAIL_HOST=localhost` y publique el puerto 1025 de Mailpit.

Sin el JDK instalado, se puede compilar y probar con Docker:

```bash
docker run --rm --network host -v /var/run/docker.sock:/var/run/docker.sock \
  -v "$PWD":/repo -v parqueos-m2:/root/.m2 -w /repo/backend maven:3-eclipse-temurin-21 mvn -B test
```

**Frontend:**

```bash
cd frontend
npm install
npm start          # http://localhost:<FRONTEND_PORT del .env> (8280 por defecto)
```

`npm start` lee `FRONTEND_PORT` del `.env` de la raíz y levanta `ng serve` en ese puerto. Si el puerto está ocupado, se detiene con un mensaje en lugar de ofrecer uno aleatorio; suele ocuparlo el contenedor `frontend` de Docker. Si ese origen no está en `CORS_ALLOWED_ORIGINS`, también avisa. Un `ng serve` sin opciones usa el puerto 4200 de Angular.

La URL del backend se define en los environments:

| Archivo | Se usa en | `apiUrl` |
|---|---|---|
| `src/environments/environment.development.ts` | `ng serve` / `npm start` | `http://localhost:8180/api` |
| `src/environments/environment.ts` | build de producción (Docker + Nginx) | `/api` (mismo origen) |

El origen del front (`http://localhost:8280`) debe estar en `CORS_ALLOWED_ORIGINS`. Para varios orígenes, sepárelos con comas. En Docker no hace falta, porque Nginx sirve el front y la API en el mismo origen.

## Pruebas

```bash
cd backend && ./mvnw test        # integración con Testcontainers (requiere Docker)
cd frontend && npx ng test --watch=false
```

## API

La documentación completa está en Swagger (`/swagger-ui.html`). Para probarla, inicie sesión con `POST /api/auth/login`, pulse **Authorize** y pegue el `accessToken`.

| Módulo | Endpoints principales |
|---|---|
| Autenticación | `POST /api/auth/login` · `refresh` · `logout` · `GET /api/auth/me` · `password/olvido` · `password/restablecer` · `password/cambiar` · `sesiones` |
| Empresas | `GET/POST /api/empresas` · `PUT /{id}` · `PATCH /{id}/estado` |
| Parqueaderos | `GET/POST /api/parqueaderos` · `PUT /{id}` · `GET/PUT /{id}/configuracion` · `/{id}/espacios` · `/{id}/espacios/generar` |
| Usuarios | `GET/POST /api/usuarios` · `PUT /{id}` · `PUT /{id}/roles` · `/{id}/desbloquear` · `/{id}/password` · `/{id}/sesiones` |
| Roles | `GET/POST /api/roles` · `PUT /{id}` · `GET /api/permisos` |
| Catálogos | `/api/catalogos/tipos-vehiculo` · `/api/catalogos/metodos-pago` · `/api/configuraciones` |
| Tarifas | `GET /api/tarifas?parqueaderoId=` · `GET /api/tarifas/vigente` · `POST` · `PUT /{id}` |
| Tickets | `POST /api/tickets/ingreso` · `GET /api/tickets` (estado, q, desde, hasta) · `GET /buscar?codigo=` · `GET /ocupacion` · `GET /{id}/liquidacion` (alias `/calcular-cobro`) · `GET /{id}/impresion` · `POST /{id}/salida` · `/{id}/salida-autorizada` · `/{id}/anular` |
| Descuentos y clientes | `/api/descuentos` · `/api/clientes` (requiere `X-Parqueadero-Id`) |
| Pagos | `POST /api/pagos` (idempotente por `idempotencyKey`) · `GET /api/pagos` (cajaId, ticketId, estado) · `GET /{id}/comprobante` · `POST /{id}/anular` |
| Cajas | `POST /api/cajas/apertura` · `GET /actual` · `GET /api/cajas` (historial) · `GET /{id}` · `GET/POST /movimientos` · `POST /movimientos/{id}/reverso` · `POST /cierre` |
| Auditoría | `GET /api/auditoria` (filtros: parqueadero, usuario, operación, entidad, fechas) |

Encabezados:
- `Authorization: Bearer <token>`
- `X-Parqueadero-Id: <id>`: el parqueadero en el que se opera. El backend valida que el usuario tenga acceso.

## Frontend

| Área | Pantallas |
|---|---|
| Acceso | Login, recuperación y restablecimiento de contraseña, cambio obligatorio en el primer ingreso |
| General | Inicio con ocupación del parqueadero, perfil con sesiones activas, selector de parqueadero |
| Operación | Ingreso rápido con impresión térmica (58/80 mm, QR y código de barras), vehículos estacionados con permanencia en vivo, salida y cobro (efectivo con vuelto y montos sugeridos, tarjeta o transferencia con referencia, comprobante impreso), descuentos, salida autorizada y anulación |
| Caja | Apertura con monto inicial, totales en vivo por forma de pago, movimientos manuales y reversos, arqueo por denominación y cierre con descuadre supervisado, historial con reporte imprimible |
| Configuración | Tarifas con reglas por tramos y vista previa del cobro, descuentos, catálogos, parámetros |
| Administración | Empresas, parqueaderos con horarios y mapa de espacios, usuarios con roles por parqueadero, roles y permisos |

El menú y las rutas se filtran con los permisos del parqueadero seleccionado; el backend vuelve a validar cada operación.
Las operaciones sensibles (descuentos que requieren autorización, ingresos manuales, ajustes, reversos, anulación de pagos y descuadres de caja) piden el usuario y la contraseña de un supervisor cuando el usuario actual no tiene el permiso.
Reportes y auditoría muestran por ahora un aviso de la fase en que se implementan.

## Estructura del repositorio

```
.
├── backend/              API REST (Spring Boot)
│   └── src/main/resources/db/migration/   migraciones Flyway (esquema y datos iniciales)
├── frontend/             SPA (Angular) + Nginx
├── docs/                 arquitectura y modelo de datos
├── docker-compose.yml
└── .env.example
```

## Estado del proyecto

- [x] **Fase 1:** arquitectura, estructura, modelo de datos y Docker
- [x] **Fase 2:** entidades, repositorios, servicios, seguridad y JWT
- [x] **Fase 3:** frontend (layout, autenticación, rutas, guards, interceptores y pantallas de administración y configuración)
- [x] **Fase 4:** ingreso y salida de vehículos, tickets, impresión y motor de cálculo de tarifas
- [x] **Fase 5:** pagos, cajas, arqueos y cierres
- [ ] Fase 6: dashboard, reportes y auditoría
- [ ] Fase 7: pruebas, endurecimiento de Docker y documentación final
