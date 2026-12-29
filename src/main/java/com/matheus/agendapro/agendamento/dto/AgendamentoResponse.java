package com.matheus.agendapro.agendamento.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;

/** clienteId vem nulo para o profissional: ele vê só o nome de quem vai atender. */
public record AgendamentoResponse(
        Long id,
        Long profissionalId,
        String profissionalNome,
        Long clienteId,
        String clienteNome,
        Long servicoId,
        String servicoNome,
        Instant inicio,
        Instant fim,
        BigDecimal preco,
        StatusDoAgendamento status) {
}
