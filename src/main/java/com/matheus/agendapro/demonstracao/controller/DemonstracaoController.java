package com.matheus.agendapro.demonstracao.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.demonstracao.dto.DemonstracaoResponse;
import com.matheus.agendapro.demonstracao.service.DemonstracaoService;

/** Só existe onde a demonstração está ligada. Nas outras instalações a rota responde 404. */
@RestController
@ConditionalOnBooleanProperty("agendapro.demonstracao.ativa")
public class DemonstracaoController {

    private final DemonstracaoService service;

    public DemonstracaoController(DemonstracaoService service) {
        this.service = service;
    }

    @PostMapping("/demonstracao")
    @ResponseStatus(HttpStatus.CREATED)
    public DemonstracaoResponse criar() {
        return service.criar();
    }
}
