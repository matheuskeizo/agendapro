package com.matheus.agendapro.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, AgendamentoProperties.class, NotificacaoProperties.class})
public class PropriedadesConfig {
}
