package com.matheus.agendapro.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.shared.excecao.MuitasTentativasException;

/** Conta tentativas por chave numa janela de 15 minutos, que começa na primeira. */
@Service
public class LimiteDeTentativas {

    static final Duration JANELA = Duration.ofMinutes(15);

    private record Contagem(int vezes, OffsetDateTime expiraEm) {
    }

    private final JdbcClient banco;
    private final Clock relogio;

    public LimiteDeTentativas(JdbcClient banco, Clock relogio) {
        this.banco = banco;
        this.relogio = relogio;
    }

    /**
     * Conta antes de conferir a senha, e num comando só: chutes simultâneos entram em fila na linha do banco e
     * nenhum escapa. Transação própria, para a contagem ficar mesmo quando o pedido termina em erro.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = MuitasTentativasException.class)
    public void contar(String chave, int limite) {
        Instant agora = relogio.instant();
        Contagem contagem = banco.sql("""
                        INSERT INTO tentativa AS t (chave, vezes, expira_em) VALUES (:chave, 1, :expira)
                        ON CONFLICT (chave) DO UPDATE SET
                            vezes = CASE WHEN t.expira_em <= :agora THEN 1 ELSE t.vezes + 1 END,
                            expira_em = CASE WHEN t.expira_em <= :agora THEN excluded.expira_em ELSE t.expira_em END
                        RETURNING vezes, expira_em
                        """)
                .param("chave", chave)
                .param("agora", agora.atOffset(ZoneOffset.UTC))
                .param("expira", agora.plus(JANELA).atOffset(ZoneOffset.UTC))
                .query((linha, numero) -> new Contagem(
                        linha.getInt("vezes"), linha.getObject("expira_em", OffsetDateTime.class)))
                .single();
        if (contagem.vezes() > limite) {
            throw new MuitasTentativasException(Duration.between(agora, contagem.expiraEm().toInstant()));
        }
    }

    @Transactional
    public void zerar(String chave) {
        banco.sql("DELETE FROM tentativa WHERE chave = :chave").param("chave", chave).update();
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS)
    @Transactional
    public void apagarVencidas() {
        banco.sql("DELETE FROM tentativa WHERE expira_em <= :agora")
                .param("agora", relogio.instant().atOffset(ZoneOffset.UTC)).update();
    }
}
