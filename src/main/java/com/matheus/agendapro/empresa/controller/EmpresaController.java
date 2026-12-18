package com.matheus.agendapro.empresa.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.empresa.dto.CadastroDeEmpresaRequest;
import com.matheus.agendapro.empresa.dto.EmpresaCriadaResponse;
import com.matheus.agendapro.empresa.service.EmpresaService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/empresas")
public class EmpresaController {

    private final EmpresaService service;

    public EmpresaController(EmpresaService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmpresaCriadaResponse cadastrar(@Valid @RequestBody CadastroDeEmpresaRequest request) {
        return service.cadastrar(request);
    }
}
