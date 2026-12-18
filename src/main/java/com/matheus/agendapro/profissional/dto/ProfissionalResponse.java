package com.matheus.agendapro.profissional.dto;

import java.util.List;

import com.matheus.agendapro.profissional.model.Profissional;

public record ProfissionalResponse(Long id, String nome, Long usuarioId, boolean ativo, List<Long> servicoIds) {

    public static ProfissionalResponse de(Profissional profissional, List<Long> servicoIds) {
        return new ProfissionalResponse(
                profissional.getId(), profissional.getNome(), profissional.getUsuarioId(), profissional.isAtivo(),
                servicoIds);
    }
}
