package com.matheus.agendapro.cliente.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Autocadastro: o cliente cria a própria conta informando o código da empresa onde quer ser atendido. */
public record CadastroDeClienteRequest(
        @NotBlank @Size(max = 30) String codigoEmpresa,
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Size(max = 20) String telefone,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 8, max = 72) String senha) {
}
