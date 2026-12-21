package com.matheus.agendapro.cliente.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** O que o cliente muda na própria ficha. O e-mail é o do login e não muda por aqui. */
public record PerfilDoClienteRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Size(max = 20) String telefone) {
}
