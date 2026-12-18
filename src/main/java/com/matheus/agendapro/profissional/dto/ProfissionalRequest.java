package com.matheus.agendapro.profissional.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * usuarioId liga o profissional a um login existente (papel PROFISSIONAL) e pode ficar em branco.
 * Na atualização, usuarioId em branco desfaz o vínculo e ativo em branco mantém o que já está.
 */
public record ProfissionalRequest(
        @NotBlank @Size(max = 100) String nome,
        Long usuarioId,
        Boolean ativo) {
}
