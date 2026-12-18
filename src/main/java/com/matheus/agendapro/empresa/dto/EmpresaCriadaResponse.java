package com.matheus.agendapro.empresa.dto;

import com.matheus.agendapro.usuario.dto.UsuarioResponse;

public record EmpresaCriadaResponse(EmpresaResponse empresa, UsuarioResponse admin) {
}
