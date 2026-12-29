package com.matheus.agendapro.cliente.dto;

import com.matheus.agendapro.cliente.model.Cliente;

/** O mínimo para escolher quem será atendido: telefone e e-mail ficam só na ficha. */
public record NomeDeClienteResponse(Long id, String nome) {

    public static NomeDeClienteResponse de(Cliente cliente) {
        return new NomeDeClienteResponse(cliente.getId(), cliente.getNome());
    }
}
