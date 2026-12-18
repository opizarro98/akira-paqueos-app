-- =====================================================================
-- V3: permiso para la salida autorizada sin cobro (procedimiento especial
-- auditado). Se asigna a SUPER_ADMIN, ADMINISTRADOR y SUPERVISOR.
-- =====================================================================
INSERT INTO permisos (codigo, nombre, modulo) VALUES
    ('TICKET_SALIDA_ESPECIAL', 'Autorizar salida sin cobro', 'TICKETS');

INSERT INTO rol_permisos (rol_id, permiso_id)
SELECT r.id, p.id FROM roles r JOIN permisos p ON p.codigo = 'TICKET_SALIDA_ESPECIAL'
WHERE r.codigo IN ('SUPER_ADMIN', 'ADMINISTRADOR', 'SUPERVISOR');
