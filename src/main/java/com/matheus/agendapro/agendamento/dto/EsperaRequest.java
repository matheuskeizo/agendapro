package com.matheus.agendapro.agendamento.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public record EsperaRequest(@NotNull Long profissionalId, @NotNull Long servicoId, @NotNull LocalDate dia) {
}
