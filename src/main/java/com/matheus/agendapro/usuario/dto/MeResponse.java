package com.matheus.agendapro.usuario.dto;

import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;

public record MeResponse(Long id, String nome, String email, Papel papel, EmpresaResumo empresa) {

    public record EmpresaResumo(Long id, String codigo, String nome, String fusoHorario) {
    }

    public static MeResponse de(Usuario usuario, Empresa empresa) {
        return new MeResponse(
                usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel(),
                new EmpresaResumo(empresa.getId(), empresa.getCodigo(), empresa.getNome(), empresa.getFusoHorario()));
    }
}
