package com.matheus.agendapro.auditoria.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.auditoria.dto.RegistroResponse;
import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.shared.dto.PaginaResponse;

/** Só o admin (regra no SegurancaConfig), e só leitura. */
@RestController
public class AuditoriaController {

    private final AuditoriaService service;
    private final SessaoAtual sessao;

    public AuditoriaController(AuditoriaService service, SessaoAtual sessao) {
        this.service = service;
        this.sessao = sessao;
    }

    @GetMapping("/auditoria")
    public PaginaResponse<RegistroResponse> listar(
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamanho) {
        return service.listar(sessao.usuario().empresaId(), busca, pagina, tamanho);
    }
}
