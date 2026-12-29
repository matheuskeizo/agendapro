package com.matheus.agendapro.agendamento.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** O dia é o da empresa; os inícios são instantes em UTC, como em toda a API. */
public record HorariosLivresResponse(Long profissionalId, Long servicoId, LocalDate dia, List<Instant> inicios) {
}
