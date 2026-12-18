package com.matheus.agendapro.profissional.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Um serviço que o profissional executa. O banco impede ligar profissional e serviço de empresas diferentes. */
@Entity
@Table(name = "profissional_servico")
public class ProfissionalServico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "profissional_id", nullable = false)
    private Long profissionalId;

    @Column(name = "servico_id", nullable = false)
    private Long servicoId;

    protected ProfissionalServico() {
    }

    public ProfissionalServico(Long empresaId, Long profissionalId, Long servicoId) {
        this.empresaId = empresaId;
        this.profissionalId = profissionalId;
        this.servicoId = servicoId;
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

    public Long getServicoId() {
        return servicoId;
    }
}
