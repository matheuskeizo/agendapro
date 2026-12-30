package com.matheus.agendapro.agendamento.dto;

import java.time.LocalDate;

public record EsperaResponse(
        Long id,
        Long profissionalId,
        String profissionalNome,
        Long servicoId,
        String servicoNome,
        LocalDate dia) {
}
