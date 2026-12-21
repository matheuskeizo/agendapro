package com.matheus.agendapro.cliente.dto;

import com.matheus.agendapro.cliente.model.Cliente;

/** usuarioId nulo quer dizer que o cliente não tem login (foi cadastrado pela recepção). */
public record ClienteResponse(Long id, String nome, String telefone, String email, Long usuarioId, boolean ativo) {

    public static ClienteResponse de(Cliente cliente) {
        return new ClienteResponse(
                cliente.getId(), cliente.getNome(), cliente.getTelefone(), cliente.getEmail(),
                cliente.getUsuarioId(), cliente.isAtivo());
    }
}
