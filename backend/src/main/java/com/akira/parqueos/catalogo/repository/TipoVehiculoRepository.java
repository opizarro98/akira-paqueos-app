package com.akira.parqueos.catalogo.repository;

import com.akira.parqueos.catalogo.domain.TipoVehiculo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TipoVehiculoRepository extends JpaRepository<TipoVehiculo, Long> {

    List<TipoVehiculo> findAllByOrderByOrdenAscNombreAsc();

    boolean existsByCodigo(String codigo);
}
