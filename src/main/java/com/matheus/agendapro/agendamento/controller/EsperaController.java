package com.matheus.agendapro.agendamento.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.agendamento.dto.EsperaRequest;
import com.matheus.agendapro.agendamento.dto.EsperaResponse;
import com.matheus.agendapro.agendamento.service.EsperaService;
import com.matheus.agendapro.auth.SessaoAtual;

import jakarta.validation.Valid;

/** Só o cliente logado, e só a própria espera. */
@RestController
@RequestMapping("/espera")
public class EsperaController {

    private final EsperaService service;
    private final SessaoAtual sessao;

    public EsperaController(EsperaService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EsperaResponse entrar(@Valid @RequestBody EsperaRequest request) {
        return service.entrar(sessao.usuario(), request);
    }

    @GetMapping
    public List<EsperaResponse> listar() {
        return service.listar(sessao.usuario());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sair(@PathVariable Long id) {
        service.sair(sessao.usuario(), id);
    }
}
