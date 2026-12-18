package com.matheus.agendapro.servico.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.servico.dto.ServicoRequest;
import com.matheus.agendapro.servico.dto.ServicoResponse;
import com.matheus.agendapro.servico.service.ServicoService;
import com.matheus.agendapro.shared.dto.PaginaResponse;

import jakarta.validation.Valid;

/** Qualquer usuário logado lê; só o admin escreve (regra no SegurancaConfig). A empresa sai do token. */
@RestController
@RequestMapping("/servicos")
public class ServicoController {

    private final ServicoService service;
    private final SessaoAtual sessao;

    public ServicoController(ServicoService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServicoResponse cadastrar(@Valid @RequestBody ServicoRequest request) {
        return service.cadastrar(sessao.usuario().empresaId(), request);
    }

    @GetMapping
    public PaginaResponse<ServicoResponse> listar(
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return service.listar(sessao.usuario().empresaId(), ativo, pagina, tamanho);
    }

    @GetMapping("/{id}")
    public ServicoResponse buscar(@PathVariable Long id) {
        return service.buscar(sessao.usuario().empresaId(), id);
    }

    @PutMapping("/{id}")
    public ServicoResponse atualizar(@PathVariable Long id, @Valid @RequestBody ServicoRequest request) {
        return service.atualizar(sessao.usuario().empresaId(), id, request);
    }
}
