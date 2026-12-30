package com.matheus.agendapro.agendamento.model;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Um horário marcado. O início conta e o fim não. O fim e o preço são copiados do serviço na marcação:
 * mudar o serviço depois não altera o que já foi combinado com o cliente.
 */
@Entity
@Table(name = "agendamento")
public class Agendamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "profissional_id", nullable = false)
    private Long profissionalId;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(name = "servico_id", nullable = false)
    private Long servicoId;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fim;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusDoAgendamento status;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "da_espera", nullable = false)
    private boolean daEspera;

    protected Agendamento() {
    }

    public Agendamento(
            Long empresaId, Long profissionalId, Long clienteId, Long servicoId, Instant inicio, Instant fim,
            BigDecimal preco, Instant criadoEm) {
        this.empresaId = empresaId;
        this.profissionalId = profissionalId;
        this.clienteId = clienteId;
        this.servicoId = servicoId;
        this.inicio = inicio;
        this.fim = fim;
        this.preco = preco;
        this.status = StatusDoAgendamento.AGENDADO;
        this.criadoEm = criadoEm;
    }

    public void remarcar(Instant inicio, Instant fim) {
        this.inicio = inicio;
        this.fim = fim;
    }

    public void mudarStatus(StatusDoAgendamento status) {
        this.status = status;
    }

    /** Quem marcou tinha sido avisado de uma vaga pela lista de espera. */
    public void marcarComoDaEspera() {
        this.daEspera = true;
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public Long getProfissionalId() {
        return profissionalId;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public Long getServicoId() {
        return servicoId;
    }

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public StatusDoAgendamento getStatus() {
        return status;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
