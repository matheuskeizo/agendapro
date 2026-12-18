package com.matheus.agendapro.profissional.controller;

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
import com.matheus.agendapro.profissional.dto.ProfissionalRequest;
import com.matheus.agendapro.profissional.dto.ProfissionalResponse;
import com.matheus.agendapro.profissional.dto.ServicosDoProfissionalRequest;
import com.matheus.agendapro.profissional.service.ProfissionalService;
import com.matheus.agendapro.shared.dto.PaginaResponse;

import jakarta.validation.Valid;

/** Qualquer usuário logado lê; só o admin escreve (regra no SegurancaConfig). A empresa sai do token. */
@RestController
@RequestMapping("/profissionais")
public class ProfissionalController {

    private final ProfissionalService service;
    private final SessaoAtual sessao;

    public ProfissionalController(ProfissionalService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfissionalResponse cadastrar(@Valid @RequestBody ProfissionalRequest request) {
        return service.cadastrar(sessao.usuario().empresaId(), request);
    }

    @GetMapping
    public PaginaResponse<ProfissionalResponse> listar(
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return service.listar(sessao.usuario().empresaId(), ativo, pagina, tamanho);
    }

    @GetMapping("/{id}")
    public ProfissionalResponse buscar(@PathVariable Long id) {
        return service.buscar(sessao.usuario().empresaId(), id);
    }

    @PutMapping("/{id}")
    public ProfissionalResponse atualizar(@PathVariable Long id, @Valid @RequestBody ProfissionalRequest request) {
        return service.atualizar(sessao.usuario().empresaId(), id, request);
    }

    @PutMapping("/{id}/servicos")
    public ProfissionalResponse definirServicos(
            @PathVariable Long id, @Valid @RequestBody ServicosDoProfissionalRequest request) {
        return service.definirServicos(sessao.usuario().empresaId(), id, request);
    }
}
