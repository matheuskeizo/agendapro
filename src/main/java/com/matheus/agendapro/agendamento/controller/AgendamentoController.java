package com.matheus.agendapro.agendamento.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.agendamento.dto.AgendamentoRequest;
import com.matheus.agendapro.agendamento.dto.AgendamentoResponse;
import com.matheus.agendapro.agendamento.dto.RemarcacaoRequest;
import com.matheus.agendapro.agendamento.service.AgendamentoService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.shared.dto.PaginaResponse;

import jakarta.validation.Valid;

/** Os quatro papéis usam estas rotas; o service decide o que cada um alcança. */
@RestController
@RequestMapping("/agendamentos")
public class AgendamentoController {

    private final AgendamentoService service;
    private final SessaoAtual sessao;

    public AgendamentoController(AgendamentoService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgendamentoResponse agendar(@Valid @RequestBody AgendamentoRequest request) {
        return service.agendar(sessao.usuario(), request);
    }

    @GetMapping
    public PaginaResponse<AgendamentoResponse> listar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamanho) {
        return service.listar(sessao.usuario(), de, ate, profissionalId, pagina, tamanho);
    }

    @GetMapping("/{id}")
    public AgendamentoResponse buscar(@PathVariable Long id) {
        return service.buscar(sessao.usuario(), id);
    }

    @PostMapping("/{id}/cancelar")
    public AgendamentoResponse cancelar(@PathVariable Long id) {
        return service.cancelar(sessao.usuario(), id);
    }

    @PostMapping("/{id}/remarcar")
    public AgendamentoResponse remarcar(@PathVariable Long id, @Valid @RequestBody RemarcacaoRequest request) {
        return service.remarcar(sessao.usuario(), id, request);
    }

    @PostMapping("/{id}/concluir")
    public AgendamentoResponse concluir(@PathVariable Long id) {
        return service.concluir(sessao.usuario(), id);
    }

    @PostMapping("/{id}/faltou")
    public AgendamentoResponse marcarFalta(@PathVariable Long id) {
        return service.marcarFalta(sessao.usuario(), id);
    }
}
