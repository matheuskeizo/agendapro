package com.matheus.agendapro;

import java.time.Instant;

import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;

/** Monta entidades já com id, que normalmente só o banco define. */
public final class ModelosDeTeste {

    public static final Instant CRIADO_EM = Instant.parse("2026-12-15T13:00:00Z");

    private ModelosDeTeste() {
    }

    public static Empresa empresa(Long id, String codigo) {
        Empresa empresa = new Empresa(codigo, "Studio " + codigo, "America/Sao_Paulo", CRIADO_EM);
        ReflectionTestUtils.setField(empresa, "id", id);
        return empresa;
    }

    public static Usuario usuario(Long id, Long empresaId, String email, String senhaHash, Papel papel) {
        Usuario usuario = new Usuario(empresaId, "Ana Souza", email, senhaHash, papel, CRIADO_EM);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }
}
