package com.matheus.agendapro.agenda.controller;

import java.time.OffsetDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.agenda.dto.BloqueioRequest;
import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.service.BloqueioService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.shared.dto.PaginaResponse;

import jakarta.validation.Valid;

/** Leitura: admin, recepção e o próprio profissional. Escrita: admin e o próprio profissional. */
@RestController
@RequestMapping("/profissionais/{profissionalId}/bloqueios")
public class BloqueioController {

    private final BloqueioService service;
    private final SessaoAtual sessao;

    public BloqueioController(BloqueioService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @GetMapping
    public PaginaResponse<BloqueioResponse> listar(
            @PathVariable Long profissionalId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime ate,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamanho) {
        return service.listar(sessao.usuario(), profissionalId, de, ate, pagina, tamanho);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BloqueioResponse cadastrar(
            @PathVariable Long profissionalId, @Valid @RequestBody BloqueioRequest request) {
        return service.cadastrar(sessao.usuario(), profissionalId, request);
    }

    @DeleteMapping("/{bloqueioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Long profissionalId, @PathVariable Long bloqueioId) {
        service.remover(sessao.usuario(), profissionalId, bloqueioId);
    }
}
