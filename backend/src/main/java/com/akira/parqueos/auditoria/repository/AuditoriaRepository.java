package com.akira.parqueos.auditoria.repository;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.domain.RegistroAuditoria;
import java.time.Instant;
import java.util.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditoriaRepository extends JpaRepository<RegistroAuditoria, Long> {

    /**
     * Búsqueda filtrada. Si todos = false, solo se devuelven registros de los parqueaderos indicados.
     */
    @Query("""
            select a from RegistroAuditoria a
            where (:todos = true or a.parqueaderoId in :parqueaderos)
              and (:parqueaderoId is null or a.parqueaderoId = :parqueaderoId)
              and (:usuarioId is null or a.usuarioId = :usuarioId)
              and (:operacion is null or a.operacion = :operacion)
              and (:entidad is null or a.entidad = :entidad)
              and (cast(:desde as timestamp) is null or a.fecha >= :desde)
              and (cast(:hasta as timestamp) is null or a.fecha < :hasta)""")
    Page<RegistroAuditoria> buscar(@Param("todos") boolean todos,
                                   @Param("parqueaderos") Collection<Long> parqueaderos,
                                   @Param("parqueaderoId") Long parqueaderoId,
                                   @Param("usuarioId") Long usuarioId,
                                   @Param("operacion") OperacionAuditoria operacion,
                                   @Param("entidad") String entidad,
                                   @Param("desde") Instant desde,
                                   @Param("hasta") Instant hasta,
                                   Pageable pageable);
}
