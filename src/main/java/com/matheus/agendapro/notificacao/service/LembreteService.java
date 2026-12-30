package com.matheus.agendapro.notificacao.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agendamento.repository.AgendamentoRepository;
import com.matheus.agendapro.config.NotificacaoProperties;

/** Rodar de novo não repete lembrete: a consulta pula quem já tem, e o índice único do banco garante. */
@Service
public class LembreteService {

    private final AgendamentoRepository agendamentos;
    private final NotificacaoService notificacoes;
    private final NotificacaoProperties propriedades;
    private final Clock relogio;

    public LembreteService(
            AgendamentoRepository agendamentos,
            NotificacaoService notificacoes,
            NotificacaoProperties propriedades,
            Clock relogio) {
        this.agendamentos = agendamentos;
        this.notificacoes = notificacoes;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    @Transactional
    public void enfileirar() {
        Instant agora = relogio.instant();
        agendamentos.semLembrete(agora, agora.plus(propriedades.antecedenciaDoLembrete()))
                .forEach(notificacoes::lembrar);
    }
}
