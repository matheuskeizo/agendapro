package com.matheus.agendapro.agenda.dto;

import java.time.Instant;

import com.matheus.agendapro.agenda.model.Bloqueio;

public record BloqueioResponse(Long id, Long profissionalId, Instant inicio, Instant fim, String motivo) {

    public static BloqueioResponse de(Bloqueio bloqueio) {
        return new BloqueioResponse(
                bloqueio.getId(), bloqueio.getProfissionalId(), bloqueio.getInicio(), bloqueio.getFim(),
                bloqueio.getMotivo());
    }
}
