package com.matheus.agendapro.notificacao;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import com.matheus.agendapro.notificacao.service.CarteiroService;
import com.matheus.agendapro.notificacao.service.LembreteService;

/** O relógio dos avisos. Desligável, para os testes chamarem cada tarefa na hora que querem. */
@Configuration
@EnableScheduling
@ConditionalOnBooleanProperty("agendapro.notificacoes.tarefas-ativas")
public class TarefasDeNotificacao {

    private final CarteiroService carteiro;
    private final LembreteService lembretes;

    public TarefasDeNotificacao(CarteiroService carteiro, LembreteService lembretes) {
        this.carteiro = carteiro;
        this.lembretes = lembretes;
    }

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.SECONDS)
    public void enviarEmails() {
        carteiro.enviarPendentes();
    }

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.MINUTES)
    public void criarLembretes() {
        lembretes.enfileirar();
    }
}
