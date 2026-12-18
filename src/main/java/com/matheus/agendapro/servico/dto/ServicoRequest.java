package com.matheus.agendapro.servico.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** No cadastro, ativo em branco vale true. Na atualização, em branco mantém o que já está. */
public record ServicoRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotNull @Min(5) @Max(720) Integer duracaoMinutos,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal preco,
        Boolean ativo) {
}
