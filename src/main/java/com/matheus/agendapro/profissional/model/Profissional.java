package com.matheus.agendapro.profissional.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Quem atende. O usuarioId é opcional: o profissional sem login é agendado pela recepção. */
@Entity
@Table(name = "profissional")
public class Profissional {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Profissional() {
    }

    public Profissional(Long empresaId, String nome, Long usuarioId, Instant criadoEm) {
        this.empresaId = empresaId;
        this.nome = nome;
        this.usuarioId = usuarioId;
        this.ativo = true;
        this.criadoEm = criadoEm;
    }

    public void atualizar(String nome, Long usuarioId) {
        this.nome = nome;
        this.usuarioId = usuarioId;
    }

    public void definirAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public String getNome() {
        return nome;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
