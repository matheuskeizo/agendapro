package com.matheus.agendapro.agendamento.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

/** inicio com o deslocamento de fuso. A equipe informa o clienteId; o cliente logado marca sempre para si. */
public record AgendamentoRequest(
        @NotNull Long profissionalId,
        @NotNull Long servicoId,
        Long clienteId,
        @NotNull OffsetDateTime inicio) {
}
