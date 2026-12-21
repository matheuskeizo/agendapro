package com.matheus.agendapro.cliente.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cadastro e atualização feitos pela recepção ou pelo admin. O e-mail é opcional (em branco vale como sem e-mail).
 * No cadastro, ativo em branco vale true. Na atualização, em branco mantém o que já está.
 */
public record ClienteRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Size(max = 20) String telefone,
        @Email @Size(max = 150) String email,
        Boolean ativo) {
}
