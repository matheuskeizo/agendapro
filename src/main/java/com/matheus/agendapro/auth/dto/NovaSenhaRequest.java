package com.matheus.agendapro.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** codigo: o que veio no link do e-mail. */
public record NovaSenhaRequest(
        @NotBlank @Size(max = 1000) String codigo,
        @NotBlank @Size(min = 8, max = 72) String novaSenha) {
}
