package com.matheus.agendapro.demonstracao.dto;

import java.util.Map;

import com.matheus.agendapro.usuario.model.Papel;

/** Um token por papel, para o visitante ver o mesmo salão com os olhos de cada um. */
public record DemonstracaoResponse(Map<Papel, String> acessos) {
}
