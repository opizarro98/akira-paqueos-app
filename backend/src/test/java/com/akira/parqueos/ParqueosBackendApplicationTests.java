package com.akira.parqueos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifica que el contexto arranca y que las migraciones Flyway aplican
 * el esquema con sus reglas de negocio críticas a nivel de base de datos.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ParqueosBackendApplicationTests {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void contextLoadsAndSeedDataExists() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM roles", Integer.class)).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM tipos_vehiculo", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM metodos_pago", Integer.class)).isEqualTo(3);
    }

    @Test
    void placaNoPuedeTenerDosTicketsActivosEnElMismoParqueadero() {
        long parq = crearParqueadero();
        long tarifa = crearTarifa(parq);
        long usuario = crearUsuario();

        insertarTicket(parq, "T-1", "ABC1234", tarifa, usuario);
        assertThatThrownBy(() -> insertarTicket(parq, "T-2", "ABC1234", tarifa, usuario))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("uq_tickets_placa_activa");
    }

    @Test
    void auditoriaEsInmutable() {
        jdbc.update("INSERT INTO auditoria (operacion) VALUES ('PRUEBA')");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM auditoria"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("No se permite eliminar");
    }

    @Test
    void noSePermitenTarifasSolapadas() {
        long parq = crearParqueadero();
        crearTarifa(parq);
        assertThatThrownBy(() -> crearTarifa(parq))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ex_tarifas_vigencia");
    }

    private long crearParqueadero() {
        Long empresa = jdbc.queryForObject("""
                INSERT INTO empresas (razon_social, nombre_comercial, ruc)
                VALUES ('Empresa Test', 'Test', '0190000000001') RETURNING id""", Long.class);
        return jdbc.queryForObject("""
                INSERT INTO parqueaderos (empresa_id, codigo, nombre_comercial, direccion, capacidad_total, espacios_disponibles)
                VALUES (?, 'P1', 'Parqueadero Test', 'Calle 1', 10, 10) RETURNING id""", Long.class, empresa);
    }

    private long crearTarifa(long parq) {
        return jdbc.queryForObject("""
                INSERT INTO tarifas (parqueadero_id, tipo_vehiculo_id, nombre, vigente_desde)
                VALUES (?, (SELECT id FROM tipos_vehiculo WHERE codigo = 'AUTOMOVIL'), 'General', now() - interval '1 day')
                RETURNING id""", Long.class, parq);
    }

    private long crearUsuario() {
        return jdbc.queryForObject("""
                INSERT INTO usuarios (username, email, password_hash, nombres, apellidos)
                VALUES ('op', 'op@test.local', 'x', 'Op', 'Test') RETURNING id""", Long.class);
    }

    private void insertarTicket(long parq, String numero, String placa, long tarifa, long usuario) {
        jdbc.update("""
                INSERT INTO tickets (parqueadero_id, numero, placa, tipo_vehiculo_id, tarifa_id, usuario_ingreso_id)
                VALUES (?, ?, ?, (SELECT id FROM tipos_vehiculo WHERE codigo = 'AUTOMOVIL'), ?, ?)""",
                parq, numero, placa, tarifa, usuario);
    }
}
