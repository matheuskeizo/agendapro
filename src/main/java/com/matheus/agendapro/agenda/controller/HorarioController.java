package com.matheus.agendapro.agenda.controller;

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

import com.matheus.agendapro.agenda.dto.HorarioRequest;
import com.matheus.agendapro.agenda.dto.HorarioResponse;
import com.matheus.agendapro.agenda.service.HorarioService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.shared.dto.PaginaResponse;

import jakarta.validation.Valid;

/**
 * Quem pode chegar aqui é decidido no SegurancaConfig (papel e método). Se o profissional é o dono da
 * agenda é decidido no service, porque depende do dado.
 */
@RestController
@RequestMapping("/profissionais/{profissionalId}/horarios")
public class HorarioController {

    private final HorarioService service;
    private final SessaoAtual sessao;

    public HorarioController(HorarioService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @GetMapping
    public PaginaResponse<HorarioResponse> listar(
            @PathVariable Long profissionalId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamanho) {
        return service.listar(sessao.usuario().empresaId(), profissionalId, pagina, tamanho);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public HorarioResponse cadastrar(
            @PathVariable Long profissionalId, @Valid @RequestBody HorarioRequest request) {
        return service.cadastrar(sessao.usuario(), profissionalId, request);
    }

    @DeleteMapping("/{horarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Long profissionalId, @PathVariable Long horarioId) {
        service.remover(sessao.usuario(), profissionalId, horarioId);
    }
}
