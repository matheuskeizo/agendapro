package com.matheus.agendapro.cliente.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.matheus.agendapro.cliente.dto.CadastroDeClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteResponse;
import com.matheus.agendapro.cliente.service.ClienteService;

import jakarta.validation.Valid;

/**
 * Rota pública, como o login: quem cria a conta ainda não tem token, então a empresa vem do código
 * no corpo. É a única rota de escrita em que a empresa não sai do token, e só cria um usuário CLIENTE.
 */
@RestController
@RequestMapping("/auth")
public class CadastroDeClienteController {

    private final ClienteService service;

    public CadastroDeClienteController(ClienteService service) {
        this.service = service;
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public ClienteResponse cadastrar(@Valid @RequestBody CadastroDeClienteRequest request) {
        return service.autocadastrar(request);
    }
}
