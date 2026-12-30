package com.matheus.agendapro.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.dto.EsqueciASenhaRequest;
import com.matheus.agendapro.auth.dto.LoginRequest;
import com.matheus.agendapro.auth.dto.NovaSenhaRequest;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.auth.service.AuthService;
import com.matheus.agendapro.auth.service.RecuperacaoDeSenhaService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService service;
    private final RecuperacaoDeSenhaService recuperacao;

    public AuthController(AuthService service, RecuperacaoDeSenhaService recuperacao) {
        this.service = service;
        this.recuperacao = recuperacao;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    /** 202 sempre, exista a conta ou não. */
    @PostMapping("/esqueci-a-senha")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void esqueciASenha(@Valid @RequestBody EsqueciASenhaRequest request) {
        recuperacao.pedir(request);
    }

    @PostMapping("/nova-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void novaSenha(@Valid @RequestBody NovaSenhaRequest request) {
        recuperacao.trocar(request);
    }
}
