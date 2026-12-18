package com.matheus.agendapro.empresa.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CadastroDeEmpresaRequest(
        @NotBlank @Size(max = 100) String nomeEmpresa,
        @NotBlank @Size(min = 3, max = 30)
        @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "deve ter só letras minúsculas, números e hífens (ex.: studio-aurora)")
        String codigo,
        @NotBlank @Size(max = 50) String fusoHorario,
        @NotBlank @Size(max = 100) String nomeAdmin,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 8, max = 72) String senha) {
}
