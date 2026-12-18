package com.akira.parqueos.parqueadero.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.akira.parqueos.parqueadero.domain.TipoSecuencia;

/**
 * Numeración correlativa por parqueadero. El UPSERT bloquea la fila hasta el fin de la
 * transacción, por lo que dos operaciones concurrentes nunca obtienen el mismo número.
 */
@Repository
@RequiredArgsConstructor
public class SecuenciaRepository {

    private final JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    public long siguiente(Long parqueaderoId, TipoSecuencia tipo) {
        Long valor = jdbc.queryForObject("""
                INSERT INTO secuencias (parqueadero_id, tipo, ultimo_valor) VALUES (?, ?, 1)
                ON CONFLICT (parqueadero_id, tipo) DO UPDATE SET ultimo_valor = secuencias.ultimo_valor + 1
                RETURNING ultimo_valor""", Long.class, parqueaderoId, tipo.name());
        return valor == null ? 1 : valor;
    }
}
