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
DB_URL=jdbc:postgresql://localhost:5433/parqueos DB_PASSWORD=<la de .env> ./mvnw spring-boot:run
```

Sin el JDK instalado, se puede compilar y probar con Docker:

```bash
docker run --rm --network host -v /var/run/docker.sock:/var/run/docker.sock \
  -v "$PWD/backend":/app -v parqueos-m2:/root/.m2 -w /app maven:3-eclipse-temurin-21 mvn -B test
```

**Frontend:**

```bash
cd frontend
npm install
npm start          # http://localhost:4200, con proxy /api -> localhost:8180
```

## Pruebas

```bash
cd backend && ./mvnw test        # integración con Testcontainers (requiere Docker)
cd frontend && npx ng test --watch=false
```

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
- [ ] Fase 2: entidades, repositorios, servicios, seguridad y JWT
- [ ] Fase 3: frontend (layout, autenticación, rutas, guards, interceptores)
- [ ] Fase 4: ingreso y salida de vehículos, tickets y cálculo de tarifas
- [ ] Fase 5: pagos, cajas, arqueos y cierres
- [ ] Fase 6: dashboard, reportes y auditoría
- [ ] Fase 7: pruebas, endurecimiento de Docker y documentación final
