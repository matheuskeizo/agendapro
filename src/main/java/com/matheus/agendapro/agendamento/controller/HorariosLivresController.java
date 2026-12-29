package com.matheus.agendapro.agendamento.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.agendamento.dto.HorariosLivresResponse;
import com.matheus.agendapro.agendamento.service.DisponibilidadeService;
import com.matheus.agendapro.auth.SessaoAtual;

/** Qualquer usuário logado consulta: a resposta diz só o que está livre, nunca quem ocupa o resto. */
@RestController
public class HorariosLivresController {

    private final DisponibilidadeService service;
    private final SessaoAtual sessao;

    public HorariosLivresController(DisponibilidadeService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @GetMapping("/profissionais/{profissionalId}/horarios-livres")
    public HorariosLivresResponse listar(
            @PathVariable Long profissionalId,
            @RequestParam Long servicoId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia) {
        return service.livres(sessao.usuario().empresaId(), profissionalId, servicoId, dia);
    }
}
