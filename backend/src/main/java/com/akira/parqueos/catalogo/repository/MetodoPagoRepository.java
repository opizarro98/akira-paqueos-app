package com.akira.parqueos.catalogo.repository;

import com.akira.parqueos.catalogo.domain.CategoriaMetodoPago;
import java.util.Optional;
import com.akira.parqueos.catalogo.domain.MetodoPago;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MetodoPagoRepository extends JpaRepository<MetodoPago, Long> {

    List<MetodoPago> findAllByOrderByOrdenAscNombreAsc();

    boolean existsByCodigo(String codigo);

    Optional<MetodoPago> findFirstByCategoriaOrderByOrdenAsc(CategoriaMetodoPago categoria);
}
