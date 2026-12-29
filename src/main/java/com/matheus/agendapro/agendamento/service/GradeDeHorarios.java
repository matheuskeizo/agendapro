package com.matheus.agendapro.agendamento.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;

/** Em que instantes um serviço pode começar num dia, olhando só o expediente (sem bloqueios nem agendamentos). */
final class GradeDeHorarios {

    private static final Duration PASSO = Duration.ofMinutes(15);

    private GradeDeHorarios() {
    }

    /** O serviço precisa caber inteiro dentro de um mesmo expediente. */
    static List<Instant> inicios(
            LocalDate dia, ZoneId fuso, List<HorarioDeTrabalho> expedientes, Duration duracao) {
        List<Instant> inicios = new ArrayList<>();
        for (HorarioDeTrabalho expediente : expedientes) {
            Instant fim = dia.atTime(expediente.getHoraFim()).atZone(fuso).toInstant();
            Instant inicio = dia.atTime(expediente.getHoraInicio()).atZone(fuso).toInstant();
            while (!inicio.plus(duracao).isAfter(fim)) {
                inicios.add(inicio);
                inicio = inicio.plus(PASSO);
            }
        }
        return inicios;
    }
}
