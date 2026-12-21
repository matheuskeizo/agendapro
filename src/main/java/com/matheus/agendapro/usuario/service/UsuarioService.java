package com.matheus.agendapro.usuario.service;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.Senhas;
import com.matheus.agendapro.shared.Textos;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.EmailJaCadastradoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.UsuarioNaoEncontradoException;
import com.matheus.agendapro.usuario.dto.MeResponse;
import com.matheus.agendapro.usuario.dto.UsuarioRequest;
import com.matheus.agendapro.usuario.dto.UsuarioResponse;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class UsuarioService {

    // o admin da empresa nasce com ela, e o cliente entra pelo autocadastro (POST /auth/cadastro)
    private static final Set<Papel> PAPEIS_QUE_O_ADMIN_CRIA = EnumSet.of(Papel.PROFISSIONAL, Papel.RECEPCAO);

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final PasswordEncoder passwordEncoder;
    private final Clock relogio;

    public UsuarioService(
            UsuarioRepository usuarios, EmpresaRepository empresas, PasswordEncoder passwordEncoder, Clock relogio) {
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.passwordEncoder = passwordEncoder;
        this.relogio = relogio;
    }

    @Transactional
    public UsuarioResponse cadastrar(Long empresaId, UsuarioRequest request) {
        if (!PAPEIS_QUE_O_ADMIN_CRIA.contains(request.papel())) {
            throw new ParametroInvalidoException("Esta rota cria apenas usuários com papel PROFISSIONAL ou RECEPCAO.");
        }
        Senhas.validarTamanho(request.senha());
        String email = Textos.normalizar(request.email());
        if (usuarios.existsByEmpresaIdAndEmail(empresaId, email)) {
            throw new EmailJaCadastradoException();
        }
        try {
            Usuario salvo = usuarios.saveAndFlush(new Usuario(
                    empresaId,
                    request.nome().strip(),
                    email,
                    passwordEncoder.encode(request.senha()),
                    request.papel(),
                    relogio.instant()));
            return UsuarioResponse.de(salvo);
        } catch (DataIntegrityViolationException e) {
            // corrida entre duas requisições com o mesmo e-mail: o banco desempata
            throw new EmailJaCadastradoException();
        }
    }

    @Transactional(readOnly = true)
    public PaginaResponse<UsuarioResponse> listar(Long empresaId, int pagina, int tamanho) {
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("nome", "id"));
        return PaginaResponse.de(usuarios.findByEmpresaId(empresaId, pedido).map(UsuarioResponse::de));
    }

    @Transactional(readOnly = true)
    public MeResponse perfil(Long usuarioId, Long empresaId) {
        Usuario usuario = usuarios.findByIdAndEmpresaId(usuarioId, empresaId)
                .orElseThrow(UsuarioNaoEncontradoException::new);
        Empresa empresa = empresas.findById(empresaId).orElseThrow(UsuarioNaoEncontradoException::new);
        return MeResponse.de(usuario, empresa);
    }
}
