package com.matheus.agendapro.agenda.dto;

import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;

public record HorarioResponse(
        Long id,
        Long profissionalId,
        int diaDaSemana,
        @JsonFormat(pattern = "HH:mm") LocalTime horaInicio,
        @JsonFormat(pattern = "HH:mm") LocalTime horaFim) {

    public static HorarioResponse de(HorarioDeTrabalho horario) {
        return new HorarioResponse(
                horario.getId(), horario.getProfissionalId(), horario.getDiaDaSemana(), horario.getHoraInicio(),
                horario.getHoraFim());
    }
}
