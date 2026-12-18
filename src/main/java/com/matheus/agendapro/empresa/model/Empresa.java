package com.matheus.agendapro.empresa.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "empresa")
public class Empresa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(name = "fuso_horario", nullable = false, length = 50)
    private String fusoHorario;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected Empresa() {
    }

    public Empresa(String codigo, String nome, String fusoHorario, Instant criadaEm) {
        this.codigo = codigo;
        this.nome = nome;
        this.fusoHorario = fusoHorario;
        this.criadaEm = criadaEm;
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNome() {
        return nome;
    }

    public String getFusoHorario() {
        return fusoHorario;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
