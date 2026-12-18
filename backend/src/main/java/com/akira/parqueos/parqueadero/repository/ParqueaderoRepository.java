package com.akira.parqueos.parqueadero.repository;

import com.akira.parqueos.parqueadero.domain.Parqueadero;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ParqueaderoRepository extends JpaRepository<Parqueadero, Long> {

    List<Parqueadero> findAllByOrderByNombreComercialAsc();

    List<Parqueadero> findByIdInOrderByNombreComercialAsc(Collection<Long> ids);

    boolean existsByEmpresaIdAndCodigo(Long empresaId, String codigo);

    boolean existsByEmpresaIdAndCodigoAndIdNot(Long empresaId, String codigo, Long id);

    /** Bloqueo pesimista para actualizar la disponibilidad de forma transaccional. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Parqueadero p where p.id = :id")
    Optional<Parqueadero> findByIdForUpdate(@Param("id") Long id);

    /**
     * Ocupa un espacio solo si hay disponibilidad (actualización atómica).
     * @return 1 si se ocupó, 0 si no había espacios
     */
    @Modifying
    @Query("update Parqueadero p set p.espaciosDisponibles = p.espaciosDisponibles - 1, p.version = p.version + 1 "
            + "where p.id = :id and p.espaciosDisponibles > 0")
    int ocuparEspacio(@Param("id") Long id);

    @Modifying
    @Query("update Parqueadero p set p.espaciosDisponibles = p.espaciosDisponibles + 1, p.version = p.version + 1 "
            + "where p.id = :id and p.espaciosDisponibles < p.capacidadTotal")
    int liberarEspacio(@Param("id") Long id);
}
