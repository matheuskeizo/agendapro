package com.matheus.agendapro.agenda.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** inicio e fim com o deslocamento de fuso, por exemplo 2026-12-20T09:00:00-03:00. */
public record BloqueioRequest(
        @NotNull OffsetDateTime inicio,
        @NotNull OffsetDateTime fim,
        @Size(max = 200) String motivo) {
}
