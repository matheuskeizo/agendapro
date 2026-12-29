package com.matheus.agendapro.agendamento.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

public record RemarcacaoRequest(@NotNull OffsetDateTime inicio) {
}
