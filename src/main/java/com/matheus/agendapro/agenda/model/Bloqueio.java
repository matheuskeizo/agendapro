package com.matheus.agendapro.agenda.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Período em que o profissional não atende (folga, férias, consulta). O início conta e o fim não. */
@Entity
@Table(name = "bloqueio")
public class Bloqueio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "profissional_id", nullable = false)
    private Long profissionalId;

    @Column(nullable = false)
    private Instant inicio;

    @Column(nullable = false)
    private Instant fim;

    @Column(length = 200)
    private String motivo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Bloqueio() {
    }

    public Bloqueio(Long empresaId, Long profissionalId, Instant inicio, Instant fim, String motivo, Instant criadoEm) {
        this.empresaId = empresaId;
        this.profissionalId = profissionalId;
        this.inicio = inicio;
        this.fim = fim;
        this.motivo = motivo;
        this.criadoEm = criadoEm;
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

    public Instant getInicio() {
        return inicio;
    }

    public Instant getFim() {
        return fim;
    }

    public String getMotivo() {
        return motivo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
