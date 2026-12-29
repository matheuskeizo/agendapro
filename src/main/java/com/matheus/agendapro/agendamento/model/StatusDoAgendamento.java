package com.matheus.agendapro.agendamento.model;

/** Todo status, menos CANCELADO, ocupa o horário do profissional. */
public enum StatusDoAgendamento {
    AGENDADO,
    CONCLUIDO,
    CANCELADO,
    FALTOU
}
