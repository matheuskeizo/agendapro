package com.matheus.agendapro.painel.dto;

import java.time.LocalDate;
import java.util.List;

public record PainelResponse(
        LocalDate de, LocalDate ate, NumerosDoPainel total, List<NumerosDoProfissional> profissionais) {

    public record NumerosDoProfissional(Long id, String nome, NumerosDoPainel numeros) {
    }
}
