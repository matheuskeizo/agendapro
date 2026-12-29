package com.matheus.agendapro.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** antecedenciaMinima: até quanto tempo antes o cliente ainda pode cancelar ou remarcar sozinho. */
@ConfigurationProperties(prefix = "agendapro.agendamento")
public record AgendamentoProperties(Duration antecedenciaMinima) {
}
