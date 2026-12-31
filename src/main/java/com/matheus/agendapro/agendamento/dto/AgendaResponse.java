package com.matheus.agendapro.agendamento.dto;

import java.util.List;

import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.dto.HorarioResponse;

/** O fundo da agenda: quando cada um atende e quando está bloqueado. Os agendamentos vêm de /agendamentos. */
public record AgendaResponse(List<HorarioResponse> expedientes, List<BloqueioResponse> bloqueios) {
}
