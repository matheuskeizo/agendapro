package com.matheus.agendapro.agendamento.model;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Um cliente que quer saber se abrir horário naquele dia (o dia é o da empresa). */
@Entity
@Table(name = "espera")
public class Espera {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(name = "profissional_id", nullable = false)
    private Long profissionalId;

    @Column(name = "servico_id", nullable = false)
    private Long servicoId;

    @Column(nullable = false)
    private LocalDate dia;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "avisada_em")
    private Instant avisadaEm;

    protected Espera() {
    }

    public Espera(
            Long empresaId, Long clienteId, Long profissionalId, Long servicoId, LocalDate dia, Instant criadaEm) {
        this.empresaId = empresaId;
        this.clienteId = clienteId;
        this.profissionalId = profissionalId;
        this.servicoId = servicoId;
        this.dia = dia;
        this.criadaEm = criadaEm;
    }

    public void registrarAviso(Instant agora) {
        this.avisadaEm = agora;
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public Long getClienteId() {
        return clienteId;
    }

    public Long getProfissionalId() {
        return profissionalId;
    }

    public Long getServicoId() {
        return servicoId;
    }

    public LocalDate getDia() {
        return dia;
    }

    public Instant getAvisadaEm() {
        return avisadaEm;
    }
}
