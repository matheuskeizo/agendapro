package com.matheus.agendapro.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** enderecoDoSite: a base dos links nos e-mails. antecedenciaDoLembrete: quanto antes do horário ele sai. */
@ConfigurationProperties(prefix = "agendapro.notificacoes")
public record NotificacaoProperties(String remetente, String enderecoDoSite, Duration antecedenciaDoLembrete) {
}
