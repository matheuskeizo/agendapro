package com.matheus.agendapro;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.cliente.model.Cliente;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;

/** Monta entidades já com id, que normalmente só o banco define. */
public final class ModelosDeTeste {

    public static final Instant CRIADO_EM = Instant.parse("2026-12-15T13:00:00Z");

    private ModelosDeTeste() {
    }

    public static Empresa empresa(Long id, String codigo) {
        Empresa empresa = new Empresa(codigo, "Studio " + codigo, "America/Sao_Paulo", CRIADO_EM);
        ReflectionTestUtils.setField(empresa, "id", id);
        return empresa;
    }

    public static Usuario usuario(Long id, Long empresaId, String email, String senhaHash, Papel papel) {
        Usuario usuario = new Usuario(empresaId, "Ana Souza", email, senhaHash, papel, CRIADO_EM);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    public static Servico servico(Long id, Long empresaId, String nome, int duracaoMinutos, String preco) {
        Servico servico = new Servico(empresaId, nome, duracaoMinutos, new BigDecimal(preco), CRIADO_EM);
        ReflectionTestUtils.setField(servico, "id", id);
        return servico;
    }

    public static Profissional profissional(Long id, Long empresaId, String nome, Long usuarioId) {
        Profissional profissional = new Profissional(empresaId, nome, usuarioId, CRIADO_EM);
        ReflectionTestUtils.setField(profissional, "id", id);
        return profissional;
    }

    public static Cliente cliente(Long id, Long empresaId, String nome, String telefone, String email, Long usuarioId) {
        Cliente cliente = new Cliente(empresaId, nome, telefone, email, usuarioId, CRIADO_EM);
        ReflectionTestUtils.setField(cliente, "id", id);
        return cliente;
    }
}
