package com.matheus.agendapro.painel.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.painel.dto.PainelResponse;
import com.matheus.agendapro.painel.service.PainelService;

/** Só o admin. de e ate são dias inteiros no fuso da empresa. */
@RestController
public class PainelController {

    private final PainelService service;
    private final SessaoAtual sessao;

    public PainelController(PainelService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @GetMapping("/painel")
    public PainelResponse consultar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return service.consultar(sessao.usuario().empresaId(), de, ate);
    }
}
