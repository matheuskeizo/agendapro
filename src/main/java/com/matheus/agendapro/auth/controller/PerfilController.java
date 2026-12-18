package com.matheus.agendapro.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.usuario.dto.MeResponse;
import com.matheus.agendapro.usuario.service.UsuarioService;

@RestController
public class PerfilController {

    private final UsuarioService usuarios;
    private final SessaoAtual sessao;

    public PerfilController(UsuarioService usuarios, SessaoAtual sessao) {
        this.usuarios = usuarios;
        this.sessao = sessao;
    }

    @GetMapping("/me")
    public MeResponse perfil() {
        UsuarioLogado logado = sessao.usuario();
        return usuarios.perfil(logado.id(), logado.empresaId());
    }
}
