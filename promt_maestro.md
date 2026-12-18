PROMPT MAESTRO: SISTEMA PROFESIONAL DE GESTIÓN DE PARQUEADEROS

Actúa como un arquitecto de software senior, analista funcional y desarrollador Full Stack experto en Java Spring Boot, Angular, PostgreSQL, diseño de bases de datos y sistemas empresariales.

Necesito desarrollar un sistema web profesional, moderno, escalable y seguro para la administración y operación de parqueaderos de vehículos.

El sistema debe permitir administrar uno o múltiples parqueaderos, controlar el ingreso y salida de vehículos, generar tickets, calcular automáticamente los valores de estacionamiento, registrar pagos, administrar cajas, controlar ingresos y generar reportes financieros y operativos.

El sistema debe tener una arquitectura profesional, buenas prácticas de programación, código limpio, modular y mantenible.

1. TECNOLOGÍAS OBLIGATORIAS

Backend:

Java 21.
Spring Boot 3.
Spring Security.
Spring Data JPA / Hibernate.
Spring Validation.
Spring Web.
JWT para autenticación y autorización.
Maven.
Arquitectura por capas o arquitectura hexagonal.

Frontend:

Angular con TypeScript.
Angular Material.
Diseño responsive.
Formularios reactivos.
Guards e interceptores HTTP.
Consumo de API REST.
Componentes reutilizables.

Base de datos:

PostgreSQL.
Relaciones correctamente normalizadas.
Llaves primarias y foráneas.
Índices para optimizar consultas.
Auditoría de registros.

Infraestructura:

Docker y Docker Compose.
Variables de entorno.
Documentación Swagger / OpenAPI.
Git.
2. ARQUITECTURA MULTIPARQUEADERO

El sistema debe soportar múltiples parqueaderos.

Cada parqueadero debe tener su propia configuración:

Nombre comercial.
RUC o identificación tributaria.
Dirección.
Teléfono.
Correo electrónico.
Logo.
Estado activo/inactivo.
Capacidad total.
Cantidad de espacios disponibles.
Configuración de tarifas.
Configuración de horarios.
Configuración de tolerancias.
Configuración de impresión de tickets.

Un usuario podrá tener acceso a uno o varios parqueaderos según sus permisos.

Los datos de cada parqueadero deben estar correctamente aislados para evitar que un usuario consulte información de otro establecimiento sin autorización.

3. MÓDULO DE AUTENTICACIÓN Y USUARIOS

Implementar:

Inicio de sesión.
Cierre de sesión.
Recuperación de contraseña.
Gestión de usuarios.
Gestión de roles.
Gestión de permisos.
Control de sesiones.
JWT.

Roles iniciales:

SUPER_ADMIN: administra todo el sistema.
ADMINISTRADOR: administra su parqueadero.
CAJERO: realiza cobros y apertura/cierre de caja.
OPERADOR: registra entradas y salidas de vehículos.
SUPERVISOR: consulta operaciones, reportes y supervisa cajas.

Implementar autorización por roles y permisos.

4. MÓDULO DE CONFIGURACIÓN DE TARIFAS

Cada parqueadero debe configurar independientemente sus tarifas.

Permitir configurar:

Precio por hora.
Precio por fracción.
Precio por media hora.
Tarifa mínima.
Tiempo de tolerancia gratuito.
Precio por día.
Tarifa nocturna.
Tarifas especiales.
Tarifas para motocicletas.
Tarifas para automóviles.
Tarifas para camionetas.
Tarifas para vehículos pesados.

La tarifa debe tener fecha de vigencia.

IMPORTANTE: Cuando se registra la entrada de un vehículo, se debe guardar una copia de la configuración tarifaria vigente para que futuros cambios de tarifas no alteren el valor de tickets que ya fueron generados.

5. MÓDULO DE INGRESO DE VEHÍCULOS

Este es uno de los módulos principales del sistema.

Crear una pantalla rápida y sencilla para registrar vehículos.

El operador debe poder:

Ingresar la placa del vehículo.
Seleccionar el tipo de vehículo.
Seleccionar el parqueadero.
Registrar observaciones.
Identificar al operador responsable.

Al presionar el botón INGRESAR VEHÍCULO, el sistema debe:

Validar que la placa no tenga otro ticket activo.
Validar que exista disponibilidad de espacios.
Obtener la fecha y hora actual del servidor.
Generar automáticamente un número único de ticket.
Registrar la placa.
Registrar el tipo de vehículo.
Guardar la fecha y hora exacta de entrada.
Guardar la tarifa vigente.
Registrar el usuario que realizó la operación.
Cambiar el estado del ticket a ACTIVO.

El sistema debe generar un ticket imprimible con:

Logo del parqueadero.
Nombre del establecimiento.
Dirección.
Número de ticket.
Placa del vehículo.
Tipo de vehículo.
Fecha de ingreso.
Hora de ingreso.
Tarifa vigente.
Código QR.
Código de barras opcional.
Mensaje informativo para el cliente.

El ticket debe poder imprimirse en impresoras térmicas de 58 mm y 80 mm.

El tiempo de permanencia debe comenzar automáticamente al momento de registrar el ingreso.

6. MÓDULO DE CONTROL DE VEHÍCULOS ESTACIONADOS

Crear una pantalla en tiempo real que muestre todos los vehículos que permanecen dentro del parqueadero.

Mostrar:

Número de ticket.
Placa.
Tipo de vehículo.
Hora de ingreso.
Tiempo transcurrido.
Tarifa aplicada.
Estado del ticket.

Agregar:

Búsqueda por placa.
Búsqueda por número de ticket.
Filtros por fecha.
Ordenamiento.
Paginación.
Indicador visual de permanencia.

El tiempo debe actualizarse automáticamente sin necesidad de recargar la página.

7. MÓDULO DE SALIDA Y COBRO DE VEHÍCULOS

Crear una pantalla para procesar la salida de vehículos.

El cajero podrá buscar el ticket mediante:

Número de ticket.
Placa del vehículo.
Código QR.

Una vez localizado el ticket, mostrar:

Número de ticket.
Placa.
Tipo de vehículo.
Fecha de entrada.
Hora de entrada.
Fecha de salida.
Hora actual.
Tiempo total de permanencia.
Tarifa aplicada.
Valor calculado.
Descuentos autorizados.
Total a pagar.

El sistema debe calcular automáticamente el valor según el tiempo de permanencia y las reglas tarifarias configuradas.

Ejemplo:

Tarifa por hora: $1.00.
Hora de ingreso: 10:00.
Hora de salida: 12:30.
Tiempo de permanencia: 2 horas y 30 minutos.
Regla tarifaria: cada hora o fracción se cobra como una hora.
Total: $3.00.

El cálculo debe ser configurable y no estar escrito directamente en el código.

Al procesar el pago, permitir seleccionar:

Efectivo.
Tarjeta.
Transferencia bancaria.
Otros medios de pago configurados.

Para pagos en efectivo:

Mostrar el total a pagar.
Permitir ingresar el valor recibido.
Calcular automáticamente el vuelto.
Validar que el valor recibido sea suficiente.
Registrar el monto recibido y el vuelto entregado.

Para pagos electrónicos:

Registrar el valor pagado.
Registrar la referencia de la transacción cuando corresponda.

Una vez confirmado el pago:

Registrar el pago.
Registrar la fecha y hora de salida.
Cambiar el ticket a PAGADO o FINALIZADO.
Liberar el espacio de estacionamiento.
Registrar el usuario que realizó el cobro.
Generar el comprobante de pago.
Permitir imprimir el comprobante.

IMPORTANTE: El ticket no debe finalizarse si el pago no se ha confirmado, salvo que exista un procedimiento especial autorizado y auditado.

8. MÓDULO DE CAJAS

Implementar un módulo completo de administración de cajas.

Cada cajero debe trabajar mediante una sesión de caja.

Apertura de caja:

Seleccionar parqueadero.
Identificar cajero.
Registrar fecha y hora.
Registrar monto inicial.
Registrar observaciones.

Movimientos de caja:

Ingresos por cobros de parqueo.
Ingresos manuales autorizados.
Egresos.
Retiros de dinero.
Gastos operativos.
Ajustes autorizados.

Cierre de caja:

El sistema debe calcular automáticamente:

Saldo inicial.
Total de ingresos en efectivo.
Total de ingresos por tarjetas.
Total de ingresos por transferencias.
Total de egresos.
Total de retiros.
Saldo esperado.
Saldo real declarado.
Diferencia o descuadre.

El cajero debe poder registrar el dinero físico contado.

El sistema debe generar un reporte de cierre de caja y mantener el historial de aperturas y cierres.

REGLAS:

Un cajero no puede tener dos cajas abiertas simultáneamente en el mismo parqueadero.
No se deben eliminar movimientos financieros.
Todo ajuste debe quedar auditado.
No se puede cerrar una caja sin registrar el arqueo.
Los pagos deben quedar asociados a una sesión de caja.
9. MÓDULO DE DASHBOARD

Crear un dashboard administrativo moderno.

Mostrar indicadores:

Total de vehículos actualmente estacionados.
Espacios disponibles.
Total de vehículos ingresados hoy.
Total de vehículos que salieron hoy.
Ingresos del día.
Ingresos del mes.
Cajas abiertas.
Cajas cerradas.
Tickets activos.
Tickets pendientes.
Ocupación del parqueadero en porcentaje.

Agregar gráficos:

Ingresos por día.
Ingresos por mes.
Vehículos por tipo.
Métodos de pago.
Ocupación del parqueadero.
Horarios de mayor demanda.
10. MÓDULO DE REPORTES

Crear reportes con filtros por fechas, parqueadero, usuario y tipo de operación.

Reportes:

Ingresos y salidas de vehículos.
Tickets generados.
Tickets pagados.
Tickets anulados.
Vehículos actualmente estacionados.
Ingresos por día.
Ingresos por mes.
Ingresos por cajero.
Ingresos por método de pago.
Historial de cajas.
Cierres y diferencias de caja.
Descuentos aplicados.
Movimientos de caja.
Vehículos frecuentes.

Permitir exportar a Excel, PDF y CSV.

11. MÓDULO DE AUDITORÍA

Registrar las operaciones importantes del sistema:

Inicio de sesión.
Registro de ingreso de vehículos.
Modificación de información.
Anulación de tickets.
Registro de pagos.
Apertura de cajas.
Cierre de cajas.
Retiros.
Ajustes.
Cambios de tarifas.
Cambios de permisos.

Cada registro debe guardar:

Usuario.
Fecha y hora.
Parqueadero.
Tipo de operación.
Registro afectado.
Valores anteriores.
Valores nuevos.
Dirección IP cuando esté disponible.

Los registros de auditoría no deben poder modificarse desde la interfaz normal.

12. MÓDULO DE CONFIGURACIONES ADICIONALES

Incluir:

Datos de la empresa.
Configuración de parqueaderos.
Configuración de tarifas.
Configuración de tipos de vehículos.
Configuración de métodos de pago.
Configuración de impresión.
Configuración de tolerancias.
Configuración de horarios.
Parámetros generales del sistema.
13. DISEÑO DE LA INTERFAZ

Crear una interfaz moderna, profesional y empresarial.

Características:

Diseño tipo SaaS.
Menú lateral.
Dashboard con tarjetas estadísticas.
Colores modernos y elegantes.
Tablas profesionales.
Formularios intuitivos.
Modales de confirmación.
Notificaciones toast.
Indicadores de estado.
Diseño responsive para computadoras, tablets y móviles.

El ingreso de vehículos y el cobro deben ser pantallas optimizadas para trabajar rápidamente, minimizando la cantidad de clics.

14. DISEÑO DE BASE DE DATOS

Diseñar una base de datos PostgreSQL normalizada y escalable.

Crear como mínimo las siguientes entidades:

empresas
parqueaderos
parqueaderos_configuracion
usuarios
roles
permisos
usuario_roles
tarifas
tarifa_detalles
tipos_vehiculo
espacios_parqueadero
tickets
tickets_tarifas_snapshot
pagos
pagos_detalles
metodos_pago
cajas
cajas_movimientos
cajas_cierres
descuentos
auditoria
configuraciones
clientes

Definir correctamente:

Relaciones.
Cardinalidades.
Claves primarias.
Claves foráneas.
Índices.
Restricciones UNIQUE.
Restricciones CHECK.
Campos de auditoría.
Estados y enumeraciones.

Utilizar DECIMAL para los valores monetarios y timestamps con zona horaria para las fechas.

15. REGLAS DE NEGOCIO CRÍTICAS
Una placa no puede tener dos tickets activos simultáneamente dentro del mismo parqueadero.
El número de ticket debe ser único.
La hora de ingreso debe provenir del servidor.
Los cálculos de tarifas deben realizarse en el backend.
El frontend nunca debe ser responsable del cálculo definitivo del cobro.
Una modificación de tarifas no debe afectar tickets activos.
No se debe registrar dos veces un mismo pago.
Los movimientos de caja deben ser trazables.
Los pagos deben estar vinculados a sus respectivos tickets.
Los espacios deben actualizarse transaccionalmente.
Las anulaciones requieren permisos especiales.
No se deben eliminar registros financieros.
Las operaciones críticas deben utilizar transacciones de base de datos.
Implementar control de concurrencia para evitar registros duplicados.
Utilizar idempotencia en operaciones críticas de pago.
16. SEGURIDAD Y CALIDAD

Implementar:

Spring Security.
JWT.
Contraseñas cifradas con BCrypt.
Validación de datos.
Protección de endpoints.
Control de acceso por roles.
Manejo global de excepciones.
Logs.
Auditoría.
Protección contra inyección SQL.
CORS configurado correctamente.
Paginación en consultas.
Pruebas unitarias.
Pruebas de integración.
17. API REST

Diseñar endpoints REST organizados por módulos.

Ejemplos:

POST /api/auth/login

GET /api/parqueaderos

POST /api/parqueaderos

GET /api/tarifas

POST /api/tarifas

POST /api/tickets/ingreso

GET /api/tickets/activos

GET /api/tickets/buscar?placa=ABC123

GET /api/tickets/{id}/calcular-cobro

POST /api/pagos

POST /api/cajas/apertura

POST /api/cajas/cierre

GET /api/cajas/movimientos

GET /api/reportes/ingresos

GET /api/dashboard/resumen

Documentar todos los endpoints mediante Swagger.

18. ENTREGABLES

Quiero que desarrolles el sistema de manera profesional y funcional.

Genera:

Diagrama de arquitectura.
Diagrama entidad-relación.
Script SQL de PostgreSQL.
Proyecto backend completo en Spring Boot.
Proyecto frontend completo en Angular.
Implementación de autenticación y autorización.
Servicios REST.
Componentes y pantallas.
Dashboard.
Módulo de ingresos y salidas.
Módulo de cobros.
Módulo de cajas.
Reportes.
Pruebas.
Docker Compose.
Documentación de instalación y ejecución.
19. FORMA DE TRABAJO

No generes únicamente ejemplos o prototipos visuales.

Necesito código funcional, conectado a PostgreSQL y con comunicación real entre Angular y Spring Boot.

Desarrolla el proyecto por fases:

FASE 1: Arquitectura, estructura de proyectos y modelo de datos.

FASE 2: Backend, entidades, repositorios, servicios, controladores y seguridad.

FASE 3: Frontend, componentes, servicios, rutas y autenticación.

FASE 4: Ingreso y salida de vehículos, tickets y cálculo de tarifas.

FASE 5: Pagos, caja, arqueos y cierres.

FASE 6: Dashboard, reportes y auditoría.

FASE 7: Pruebas, Docker y documentación.

Antes de avanzar a la siguiente fase, verifica que la anterior funcione correctamente.

No omitas archivos importantes ni utilices código ficticio como implementación definitiva.

Mantén una estructura modular, nombres consistentes y buenas prácticas de desarrollo.

El resultado debe ser un sistema comercial profesional, escalable y preparado para implementarse en parqueaderos reales.