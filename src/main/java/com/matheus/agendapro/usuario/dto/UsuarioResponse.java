package com.matheus.agendapro.usuario.dto;

import java.time.Instant;

import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;

public record UsuarioResponse(Long id, String nome, String email, Papel papel, boolean ativo, Instant criadoEm) {

    public static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel(),
                usuario.isAtivo(), usuario.getCriadoEm());
    }
}
