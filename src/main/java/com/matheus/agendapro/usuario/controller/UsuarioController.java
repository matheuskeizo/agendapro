package com.matheus.agendapro.usuario.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.usuario.dto.UsuarioRequest;
import com.matheus.agendapro.usuario.dto.UsuarioResponse;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.service.UsuarioService;

import jakarta.validation.Valid;

/** Só o admin chega aqui: a regra está no SegurancaConfig. A empresa sai sempre do token. */
@RestController
@RequestMapping("/usuarios")
public class UsuarioController {

    private final UsuarioService service;
    private final SessaoAtual sessao;

    public UsuarioController(UsuarioService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrar(@Valid @RequestBody UsuarioRequest request) {
        return service.cadastrar(sessao.usuario().empresaId(), request);
    }

    @GetMapping
    public PaginaResponse<UsuarioResponse> listar(
            @RequestParam(required = false) Papel papel,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return service.listar(sessao.usuario().empresaId(), papel, pagina, tamanho);
    }

    @PostMapping("/{id}/desativar")
    public UsuarioResponse desativar(@PathVariable Long id) {
        return service.definirAcesso(sessao.usuario().empresaId(), id, false);
    }

    @PostMapping("/{id}/ativar")
    public UsuarioResponse ativar(@PathVariable Long id) {
        return service.definirAcesso(sessao.usuario().empresaId(), id, true);
    }
}
