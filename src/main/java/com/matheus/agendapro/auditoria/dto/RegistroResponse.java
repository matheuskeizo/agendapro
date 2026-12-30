package com.matheus.agendapro.auditoria.dto;

import java.time.Instant;

/** Uma linha do histórico: quando, quem e o quê. */
public record RegistroResponse(Long id, Instant em, String quem, String descricao) {
}
