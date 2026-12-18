package com.matheus.agendapro.empresa.dto;

import java.time.Instant;

import com.matheus.agendapro.empresa.model.Empresa;

public record EmpresaResponse(Long id, String codigo, String nome, String fusoHorario, Instant criadaEm) {

    public static EmpresaResponse de(Empresa empresa) {
        return new EmpresaResponse(
                empresa.getId(), empresa.getCodigo(), empresa.getNome(), empresa.getFusoHorario(), empresa.getCriadaEm());
    }
}
