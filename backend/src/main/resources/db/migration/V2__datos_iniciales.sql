-- =====================================================================
-- AKIRA PARQUEOS - Datos iniciales (catálogos, roles y permisos)
-- El usuario SUPER_ADMIN inicial NO se crea aquí: lo crea el backend al
-- arrancar a partir de variables de entorno (sin contraseñas en el repo).
-- =====================================================================

-- ---------------------------------------------------------------------
-- Permisos
-- ---------------------------------------------------------------------
INSERT INTO permisos (codigo, nombre, modulo) VALUES
    ('EMPRESA_GESTIONAR',      'Gestionar empresas',                     'EMPRESAS'),
    ('PARQUEADERO_VER',        'Ver parqueaderos',                       'PARQUEADEROS'),
    ('PARQUEADERO_GESTIONAR',  'Crear y editar parqueaderos',            'PARQUEADEROS'),
    ('ESPACIO_GESTIONAR',      'Gestionar espacios de parqueo',          'PARQUEADEROS'),
    ('USUARIO_VER',            'Ver usuarios',                           'SEGURIDAD'),
    ('USUARIO_GESTIONAR',      'Crear y editar usuarios',                'SEGURIDAD'),
    ('ROL_GESTIONAR',          'Gestionar roles y permisos',             'SEGURIDAD'),
    ('SESION_GESTIONAR',       'Ver y revocar sesiones',                 'SEGURIDAD'),
    ('TARIFA_VER',             'Ver tarifas',                            'TARIFAS'),
    ('TARIFA_GESTIONAR',       'Crear y editar tarifas',                 'TARIFAS'),
    ('TICKET_INGRESAR',        'Registrar ingreso de vehículos',         'TICKETS'),
    ('TICKET_VER',             'Ver tickets y vehículos estacionados',   'TICKETS'),
    ('TICKET_SALIDA',          'Procesar salida de vehículos',           'TICKETS'),
    ('TICKET_ANULAR',          'Anular tickets',                         'TICKETS'),
    ('TICKET_REIMPRIMIR',      'Reimprimir tickets',                     'TICKETS'),
    ('PAGO_REGISTRAR',         'Registrar cobros',                       'PAGOS'),
    ('PAGO_ANULAR',            'Anular pagos',                           'PAGOS'),
    ('DESCUENTO_APLICAR',      'Aplicar descuentos',                     'PAGOS'),
    ('DESCUENTO_AUTORIZAR',    'Autorizar descuentos',                   'PAGOS'),
    ('DESCUENTO_GESTIONAR',    'Configurar descuentos',                  'PAGOS'),
    ('CAJA_OPERAR',            'Abrir, operar y cerrar su caja',         'CAJAS'),
    ('CAJA_MOVIMIENTO',        'Registrar egresos y retiros',            'CAJAS'),
    ('CAJA_AJUSTE_AUTORIZAR',  'Autorizar ajustes e ingresos manuales',  'CAJAS'),
    ('CAJA_SUPERVISAR',        'Supervisar cajas de otros usuarios',     'CAJAS'),
    ('CLIENTE_GESTIONAR',      'Gestionar clientes',                     'CLIENTES'),
    ('DASHBOARD_VER',          'Ver dashboard',                          'DASHBOARD'),
    ('REPORTE_VER',            'Ver reportes',                           'REPORTES'),
    ('REPORTE_EXPORTAR',       'Exportar reportes',                      'REPORTES'),
    ('AUDITORIA_VER',          'Consultar auditoría',                    'AUDITORIA'),
    ('CONFIG_GESTIONAR',       'Gestionar configuraciones y catálogos',  'CONFIGURACION');

-- ---------------------------------------------------------------------
-- Roles
-- ---------------------------------------------------------------------
INSERT INTO roles (codigo, nombre, descripcion, alcance, sistema) VALUES
    ('SUPER_ADMIN',   'Super administrador', 'Administra todo el sistema',                         'GLOBAL',      TRUE),
    ('ADMINISTRADOR', 'Administrador',       'Administra su parqueadero',                          'PARQUEADERO', TRUE),
    ('CAJERO',        'Cajero',              'Realiza cobros y apertura/cierre de caja',           'PARQUEADERO', TRUE),
    ('OPERADOR',      'Operador',            'Registra entradas y salidas de vehículos',           'PARQUEADERO', TRUE),
    ('SUPERVISOR',    'Supervisor',          'Consulta operaciones, reportes y supervisa cajas',   'PARQUEADERO', TRUE);

-- SUPER_ADMIN: todos los permisos
INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permisos p WHERE r.codigo = 'SUPER_ADMIN';

-- ADMINISTRADOR: todo excepto gestión de empresas
INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permisos p
WHERE r.codigo = 'ADMINISTRADOR' AND p.codigo <> 'EMPRESA_GESTIONAR';

-- CAJERO
INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo IN (
    'PARQUEADERO_VER', 'TARIFA_VER', 'TICKET_VER', 'TICKET_SALIDA', 'TICKET_REIMPRIMIR',
    'PAGO_REGISTRAR', 'DESCUENTO_APLICAR', 'CAJA_OPERAR', 'CAJA_MOVIMIENTO', 'CLIENTE_GESTIONAR', 'DASHBOARD_VER')
WHERE r.codigo = 'CAJERO';

-- OPERADOR
INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo IN (
    'PARQUEADERO_VER', 'TARIFA_VER', 'TICKET_INGRESAR', 'TICKET_VER', 'TICKET_SALIDA', 'TICKET_REIMPRIMIR', 'DASHBOARD_VER')
WHERE r.codigo = 'OPERADOR';

-- SUPERVISOR
INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo IN (
    'PARQUEADERO_VER', 'USUARIO_VER', 'TARIFA_VER', 'TICKET_VER', 'TICKET_ANULAR',
    'PAGO_ANULAR', 'DESCUENTO_AUTORIZAR', 'CAJA_AJUSTE_AUTORIZAR', 'CAJA_SUPERVISAR',
    'DASHBOARD_VER', 'REPORTE_VER', 'REPORTE_EXPORTAR', 'AUDITORIA_VER')
WHERE r.codigo = 'SUPERVISOR';

-- ---------------------------------------------------------------------
-- Tipos de vehículo
-- ---------------------------------------------------------------------
INSERT INTO tipos_vehiculo (codigo, nombre, icono, orden) VALUES
    ('MOTOCICLETA', 'Motocicleta',      'two_wheeler',    1),
    ('AUTOMOVIL',   'Automóvil',        'directions_car', 2),
    ('CAMIONETA',   'Camioneta',        'airport_shuttle',3),
    ('PESADO',      'Vehículo pesado',  'local_shipping', 4);

-- ---------------------------------------------------------------------
-- Métodos de pago
-- ---------------------------------------------------------------------
INSERT INTO metodos_pago (codigo, nombre, categoria, requiere_referencia, permite_vuelto, orden) VALUES
    ('EFECTIVO',      'Efectivo',               'EFECTIVO',      FALSE, TRUE,  1),
    ('TARJETA',       'Tarjeta débito/crédito', 'TARJETA',       TRUE,  FALSE, 2),
    ('TRANSFERENCIA', 'Transferencia bancaria', 'TRANSFERENCIA', TRUE,  FALSE, 3);

-- ---------------------------------------------------------------------
-- Parámetros generales
-- ---------------------------------------------------------------------
INSERT INTO configuraciones (clave, valor, tipo_dato, descripcion) VALUES
    ('seguridad.max_intentos_login',       '5',    'INTEGER', 'Intentos fallidos antes de bloquear el usuario'),
    ('seguridad.password_reset_minutos',   '30',   'INTEGER', 'Vigencia del enlace de recuperación de contraseña'),
    ('tickets.dias_alerta_permanencia',    '1',    'INTEGER', 'Días de permanencia para marcar alerta en el monitor'),
    ('tickets.horas_alerta_amarilla',      '4',    'INTEGER', 'Horas de permanencia para indicador amarillo'),
    ('tickets.horas_alerta_roja',          '12',   'INTEGER', 'Horas de permanencia para indicador rojo'),
    ('caja.diferencia_tolerada',           '0.00', 'DECIMAL', 'Descuadre permitido sin requerir supervisión');
