package com.matheus.agendapro.usuario.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Papel papel;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "versao_da_sessao", nullable = false)
    private int versaoDaSessao;

    protected Usuario() {
    }

    public Usuario(Long empresaId, String nome, String email, String senhaHash, Papel papel, Instant criadoEm) {
        this.empresaId = empresaId;
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
        this.papel = papel;
        this.ativo = true;
        this.criadoEm = criadoEm;
        this.versaoDaSessao = 1;
    }

    /** Mantém o nome do login igual ao da ficha do cliente. */
    public void renomear(String nome) {
        this.nome = nome;
    }

    /** Desativar encerra as sessões abertas, e reativar não as traz de volta. */
    public void definirAtivo(boolean ativo) {
        if (this.ativo && !ativo) {
            versaoDaSessao++;
        }
        this.ativo = ativo;
    }

    /** Encerra todas as sessões abertas, inclusive a de quem trocou: ela recebe um token novo. */
    public void trocarSenha(String novoHash) {
        this.senhaHash = novoHash;
        versaoDaSessao++;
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

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Papel getPapel() {
        return papel;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public int getVersaoDaSessao() {
        return versaoDaSessao;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
