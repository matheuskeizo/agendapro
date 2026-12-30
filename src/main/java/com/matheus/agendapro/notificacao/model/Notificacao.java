package com.matheus.agendapro.notificacao.model;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Um e-mail na fila, já com o texto pronto: o que foi combinado não muda se o cadastro mudar depois. */
@Entity
@Table(name = "notificacao")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoDeNotificacao tipo;

    @Column(nullable = false, length = 150)
    private String destinatario;

    @Column(name = "agendamento_id")
    private Long agendamentoId;

    private Instant inicio;

    @Column(nullable = false, length = 150)
    private String assunto;

    @Column(nullable = false)
    private String texto;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "proxima_tentativa_em", nullable = false)
    private Instant proximaTentativaEm;

    @Column(nullable = false)
    private int tentativas;

    @Column(name = "enviada_em")
    private Instant enviadaEm;

    protected Notificacao() {
    }

    public Notificacao(
            Long empresaId, TipoDeNotificacao tipo, String destinatario, Long agendamentoId, Instant inicio,
            String assunto, String texto, Instant criadaEm) {
        this.empresaId = empresaId;
        this.tipo = tipo;
        this.destinatario = destinatario;
        this.agendamentoId = agendamentoId;
        this.inicio = inicio;
        this.assunto = assunto;
        this.texto = texto;
        this.criadaEm = criadaEm;
        this.proximaTentativaEm = criadaEm;
    }

    public void registrarEnvio(Instant agora) {
        this.enviadaEm = agora;
        if (tipo == TipoDeNotificacao.SENHA) {
            // o link abre a conta de alguém: depois de entregue, não há por que guardá-lo
            this.texto = "";
        }
    }

    /** Espera 2, 4, 8... minutos: um servidor fora do ar não recebe uma enxurrada quando volta. */
    public void registrarFalha(Instant agora) {
        this.tentativas++;
        this.proximaTentativaEm = agora.plus(Duration.ofMinutes(1L << tentativas));
    }

    public Long getId() {
        return id;
    }

    public String getDestinatario() {
        return destinatario;
    }

    public String getAssunto() {
        return assunto;
    }

    public String getTexto() {
        return texto;
    }

    public int getTentativas() {
        return tentativas;
    }

    public Instant getProximaTentativaEm() {
        return proximaTentativaEm;
    }

    public Instant getEnviadaEm() {
        return enviadaEm;
    }
}
