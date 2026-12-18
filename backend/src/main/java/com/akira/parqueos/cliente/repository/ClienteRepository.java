package com.akira.parqueos.cliente.repository;

import com.akira.parqueos.cliente.domain.Cliente;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    @Query("""
            select c from Cliente c
            where c.empresaId in :empresas
              and (:q is null or lower(c.nombres) like lower(concat('%', cast(:q as string), '%'))
                   or c.identificacion like concat(cast(:q as string), '%'))""")
    Page<Cliente> buscar(@Param("empresas") Collection<Long> empresas, @Param("q") String q, Pageable pageable);

    Optional<Cliente> findByEmpresaIdAndIdentificacion(Long empresaId, String identificacion);

    boolean existsByEmpresaIdAndIdentificacion(Long empresaId, String identificacion);
}
