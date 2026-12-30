package com.matheus.agendapro.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.auth.dto.TrocaDeSenhaRequest;
import com.matheus.agendapro.auth.service.AuthService;
import com.matheus.agendapro.usuario.dto.MeResponse;
import com.matheus.agendapro.usuario.service.UsuarioService;

import jakarta.validation.Valid;

@RestController
public class PerfilController {

    private final UsuarioService usuarios;
    private final AuthService auth;
    private final SessaoAtual sessao;

    public PerfilController(UsuarioService usuarios, AuthService auth, SessaoAtual sessao) {
        this.usuarios = usuarios;
        this.auth = auth;
        this.sessao = sessao;
    }

    @GetMapping("/me")
    public MeResponse perfil() {
        UsuarioLogado logado = sessao.usuario();
        return usuarios.perfil(logado.id(), logado.empresaId());
    }

    /** O token novo vem na resposta: o que foi usado aqui deixa de valer, como todos os outros. */
    @PutMapping("/me/senha")
    public TokenResponse trocarSenha(@Valid @RequestBody TrocaDeSenhaRequest request) {
        return auth.trocarSenha(sessao.usuario(), request);
    }
}
