package com.matheus.agendapro.painel.dto;

import java.math.BigDecimal;

/**
 * faturado: soma dos concluídos. previstos: ainda vão acontecer. semBaixa: já passaram e ninguém disse se foram
 * concluídos ou se o cliente faltou. recuperados: marcados por quem foi avisado pela lista de espera e que não
 * foram cancelados nem viraram falta.
 */
public record NumerosDoPainel(
        long concluidos,
        BigDecimal faturado,
        long previstos,
        BigDecimal valorPrevisto,
        long semBaixa,
        long faltas,
        BigDecimal perdidoEmFaltas,
        long cancelados,
        long recuperados,
        BigDecimal valorRecuperado) {

    public static final NumerosDoPainel ZERO = new NumerosDoPainel(
            0, BigDecimal.ZERO, 0, BigDecimal.ZERO, 0, 0, BigDecimal.ZERO, 0, 0, BigDecimal.ZERO);

    public NumerosDoPainel mais(NumerosDoPainel outro) {
        return new NumerosDoPainel(
                concluidos + outro.concluidos,
                faturado.add(outro.faturado),
                previstos + outro.previstos,
                valorPrevisto.add(outro.valorPrevisto),
                semBaixa + outro.semBaixa,
                faltas + outro.faltas,
                perdidoEmFaltas.add(outro.perdidoEmFaltas),
                cancelados + outro.cancelados,
                recuperados + outro.recuperados,
                valorRecuperado.add(outro.valorRecuperado));
    }
}
