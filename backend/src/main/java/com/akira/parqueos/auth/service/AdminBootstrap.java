package com.akira.parqueos.auth.service;

import com.akira.parqueos.config.AppProperties;
import com.akira.parqueos.usuario.domain.Rol;
import com.akira.parqueos.usuario.domain.Usuario;
import com.akira.parqueos.usuario.domain.UsuarioRol;
import com.akira.parqueos.usuario.repository.RolRepository;
import com.akira.parqueos.usuario.repository.UsuarioRepository;
import com.akira.parqueos.usuario.repository.UsuarioRolRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crea el SUPER_ADMIN inicial a partir de variables de entorno si todavía no existe ninguno.
 * Así no se guardan contraseñas en las migraciones ni en el repositorio.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AppProperties props;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioRolRepository usuarioRolRepository;
    private final RolRepository rolRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarioRolRepository.existeSuperAdmin()) {
            return;
        }
        AppProperties.Bootstrap cfg = props.bootstrap();
        if (cfg == null || cfg.adminPassword() == null || cfg.adminPassword().isBlank()) {
            log.warn("No existe ningún SUPER_ADMIN. Defina ADMIN_PASSWORD para crearlo al iniciar.");
            return;
        }
        if (cfg.adminPassword().length() < 8) {
            log.error("ADMIN_PASSWORD debe tener al menos 8 caracteres. No se creó el SUPER_ADMIN.");
            return;
        }
        if (usuarioRepository.existsByUsernameIgnoreCase(cfg.adminUsername())) {
            log.error("Ya existe el usuario '{}' pero sin rol SUPER_ADMIN. Asígnelo manualmente.", cfg.adminUsername());
            return;
        }
        Usuario admin = new Usuario();
        admin.setUsername(cfg.adminUsername());
        admin.setEmail(cfg.adminEmail());
        admin.setNombres("Administrador");
        admin.setApellidos("del Sistema");
        admin.setPasswordHash(passwordEncoder.encode(cfg.adminPassword()));
        admin.setPasswordCambiadoEn(Instant.now());
        usuarioRepository.save(admin);

        Rol rol = rolRepository.findByCodigo(Rol.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("No existe el rol SUPER_ADMIN"));
        UsuarioRol ur = new UsuarioRol();
        ur.setUsuario(admin);
        ur.setRol(rol);
        usuarioRolRepository.save(ur);
        log.info("SUPER_ADMIN inicial '{}' creado", admin.getUsername());
    }
}
