package com.matheus.agendapro.profissional.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A lista substitui os serviços que o profissional executa hoje. Lista vazia remove todos. */
public record ServicosDoProfissionalRequest(@NotNull @Size(max = 200) List<@NotNull Long> servicoIds) {
}
