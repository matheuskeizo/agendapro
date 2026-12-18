package com.matheus.agendapro.agenda.dto;

import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** diaDaSemana de 1 (segunda) a 7 (domingo). Horas no formato HH:mm, na hora local da empresa. */
public record HorarioRequest(
        @NotNull @Min(1) @Max(7) Integer diaDaSemana,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime horaInicio,
        @NotNull @JsonFormat(pattern = "HH:mm") LocalTime horaFim) {
}
