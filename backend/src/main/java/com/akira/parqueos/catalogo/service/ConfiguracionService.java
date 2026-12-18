package com.akira.parqueos.catalogo.service;

import com.akira.parqueos.auditoria.domain.OperacionAuditoria;
import com.akira.parqueos.auditoria.service.AuditoriaService;
import com.akira.parqueos.catalogo.domain.Configuracion;
import com.akira.parqueos.catalogo.domain.TipoDato;
import com.akira.parqueos.catalogo.dto.ConfiguracionDtos.ConfiguracionRequest;
import com.akira.parqueos.catalogo.dto.ConfiguracionDtos.ConfiguracionResponse;
import com.akira.parqueos.catalogo.repository.ConfiguracionRepository;
import com.akira.parqueos.common.exception.RecursoNoEncontradoException;
import com.akira.parqueos.common.exception.ReglaNegocioException;
import com.akira.parqueos.seguridad.ContextoSeguridad;
import com.akira.parqueos.seguridad.Permisos;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Parámetros del sistema. Un parámetro de parqueadero sobrescribe al global con la misma clave.
 */
@Service
@RequiredArgsConstructor
public class ConfiguracionService {

    private final ConfiguracionRepository repository;
    private final ContextoSeguridad contexto;
    private final AuditoriaService auditoria;
    private final JsonMapper jsonMapper;

    @Transactional(readOnly = true)
    public int entero(Long parqueaderoId, String clave, int porDefecto) {
        return valor(parqueaderoId, clave).map(v -> {
            try {
                return Integer.parseInt(v.trim());
            } catch (NumberFormatException e) {
                return porDefecto;
            }
        }).orElse(porDefecto);
    }

    @Transactional(readOnly = true)
    public Optional<String> valor(Long parqueaderoId, String clave) {
        if (parqueaderoId != null) {
            Optional<Configuracion> propia = repository.findByParqueaderoIdAndClave(parqueaderoId, clave);
            if (propia.isPresent()) {
                return propia.map(Configuracion::getValor);
            }
        }
        return repository.findByParqueaderoIdIsNullAndClave(clave).map(Configuracion::getValor);
    }

    @Transactional(readOnly = true)
    public List<ConfiguracionResponse> listar(Long parqueaderoId) {
        if (parqueaderoId == null) {
            return repository.findByParqueaderoIdIsNullOrderByClaveAsc().stream().map(ConfiguracionResponse::de).toList();
        }
        contexto.requierePermisoEn(parqueaderoId, Permisos.CONFIG_GESTIONAR);
        return repository.findByParqueaderoIdOrderByClaveAsc(parqueaderoId).stream()
                .map(ConfiguracionResponse::de).toList();
    }

    /** Crea o actualiza un parámetro (global o del parqueadero indicado). */
    @Transactional
    public ConfiguracionResponse guardar(Long parqueaderoId, String clave, ConfiguracionRequest req) {
        if (parqueaderoId == null) {
            contexto.requierePermisoGlobal(Permisos.CONFIG_GESTIONAR);
        } else {
            contexto.requierePermisoEn(parqueaderoId, Permisos.CONFIG_GESTIONAR);
        }
        Optional<Configuracion> existente = parqueaderoId == null
                ? repository.findByParqueaderoIdIsNullAndClave(clave)
                : repository.findByParqueaderoIdAndClave(parqueaderoId, clave);

        Configuracion c;
        ConfiguracionResponse antes = null;
        if (existente.isPresent()) {
            c = existente.get();
            if (!c.isEditable()) {
                throw new ReglaNegocioException("CONFIG_NO_EDITABLE", "El parámetro " + clave + " no es editable");
            }
            antes = ConfiguracionResponse.de(c);
        } else {
            // Un parámetro de parqueadero solo puede sobrescribir uno global existente
            Configuracion global = repository.findByParqueaderoIdIsNullAndClave(clave).orElse(null);
            if (parqueaderoId != null && global == null) {
                throw new RecursoNoEncontradoException("Parámetro", clave);
            }
            c = new Configuracion();
            c.setParqueaderoId(parqueaderoId);
            c.setClave(clave);
            c.setTipoDato(global != null ? global.getTipoDato()
                    : req.tipoDato() != null ? req.tipoDato() : TipoDato.STRING);
            c.setDescripcion(global != null ? global.getDescripcion() : req.descripcion());
        }
        validarValor(c.getTipoDato(), req.valor());
        c.setValor(req.valor().trim());
        repository.save(c);
        ConfiguracionResponse despues = ConfiguracionResponse.de(c);
        auditoria.registrar(OperacionAuditoria.ACTUALIZAR, "configuraciones", clave, parqueaderoId, antes, despues);
        return despues;
    }

    private void validarValor(TipoDato tipo, String valor) {
        try {
            switch (tipo) {
                case INTEGER -> Integer.parseInt(valor.trim());
                case DECIMAL -> new BigDecimal(valor.trim());
                case BOOLEAN -> {
                    if (!valor.trim().equalsIgnoreCase("true") && !valor.trim().equalsIgnoreCase("false")) {
                        throw new IllegalArgumentException();
                    }
                }
                case JSON -> jsonMapper.readTree(valor);
                case STRING -> { }
            }
        } catch (RuntimeException e) {
            throw new ReglaNegocioException("CONFIG_VALOR_INVALIDO", "El valor no es un " + tipo + " válido");
        }
    }
}
