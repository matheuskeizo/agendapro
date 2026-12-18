package com.matheus.agendapro.empresa.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.empresa.dto.CadastroDeEmpresaRequest;
import com.matheus.agendapro.empresa.dto.EmpresaCriadaResponse;
import com.matheus.agendapro.empresa.dto.EmpresaResponse;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.Senhas;
import com.matheus.agendapro.shared.Textos;
import com.matheus.agendapro.shared.excecao.CodigoDeEmpresaEmUsoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.usuario.dto.UsuarioResponse;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class EmpresaService {

    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final Clock relogio;

    public EmpresaService(
            EmpresaRepository empresas, UsuarioRepository usuarios, PasswordEncoder passwordEncoder, Clock relogio) {
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.relogio = relogio;
    }

    /** Cria a empresa e o primeiro admin dela numa transação só: ou saem os dois, ou nenhum. */
    @Transactional
    public EmpresaCriadaResponse cadastrar(CadastroDeEmpresaRequest request) {
        validarFuso(request.fusoHorario());
        Senhas.validarTamanho(request.senha());
        if (empresas.existsByCodigo(request.codigo())) {
            throw new CodigoDeEmpresaEmUsoException();
        }

        Instant agora = relogio.instant();
        Empresa empresa;
        try {
            empresa = empresas.saveAndFlush(
                    new Empresa(request.codigo(), request.nomeEmpresa().strip(), request.fusoHorario(), agora));
        } catch (DataIntegrityViolationException e) {
            // duas requisições com o mesmo código passaram juntas pela checagem acima; o banco desempata
            throw new CodigoDeEmpresaEmUsoException();
        }

        Usuario admin = usuarios.save(new Usuario(
                empresa.getId(),
                request.nomeAdmin().strip(),
                Textos.normalizar(request.email()),
                passwordEncoder.encode(request.senha()),
                Papel.ADMIN,
                agora));

        return new EmpresaCriadaResponse(EmpresaResponse.de(empresa), UsuarioResponse.de(admin));
    }

    private static void validarFuso(String fusoHorario) {
        // ZoneId.of aceitaria também "+03:00" e "GMT+3"; aqui só entram regiões, como America/Sao_Paulo
        if (!ZoneId.getAvailableZoneIds().contains(fusoHorario)) {
            throw new ParametroInvalidoException(
                    "Fuso horário inválido. Use um identificador de região, como America/Sao_Paulo.");
        }
    }
}
