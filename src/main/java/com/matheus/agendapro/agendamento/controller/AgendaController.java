package com.matheus.agendapro.agendamento.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.agendamento.dto.AgendaResponse;
import com.matheus.agendapro.agendamento.service.AgendaService;
import com.matheus.agendapro.auth.SessaoAtual;

/** Só a equipe. O service limita o profissional à própria agenda. */
@RestController
public class AgendaController {

    private final AgendaService service;
    private final SessaoAtual sessao;

    public AgendaController(AgendaService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @GetMapping("/agenda")
    public AgendaResponse consultar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return service.consultar(sessao.usuario(), de, ate);
    }
}
