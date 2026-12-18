package com.matheus.agendapro.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 30) String codigoEmpresa,
        @NotBlank @Size(max = 150) String email,
        @NotBlank @Size(max = 72) String senha) {
}
