package com.matheus.agendapro.auth;

import com.matheus.agendapro.usuario.model.Papel;

/** Quem está fazendo a requisição, lido do token JWT. */
public record UsuarioLogado(Long id, Long empresaId, Papel papel) {
}
