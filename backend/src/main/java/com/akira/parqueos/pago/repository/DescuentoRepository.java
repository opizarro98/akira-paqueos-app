package com.akira.parqueos.pago.repository;

import com.akira.parqueos.pago.domain.Descuento;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DescuentoRepository extends JpaRepository<Descuento, Long> {

    /** Descuentos de los parqueaderos indicados más los globales. */
    @Query("""
            select d from Descuento d
            where d.parqueaderoId is null or d.parqueaderoId in :parqueaderos
            order by d.nombre""")
    List<Descuento> findDisponibles(@Param("parqueaderos") Collection<Long> parqueaderos);

    List<Descuento> findAllByOrderByNombreAsc();
}
