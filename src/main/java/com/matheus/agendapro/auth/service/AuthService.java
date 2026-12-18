package com.matheus.agendapro.auth.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.matheus.agendapro.auth.dto.LoginRequest;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.Senhas;
import com.matheus.agendapro.shared.Textos;
import com.matheus.agendapro.shared.excecao.CredenciaisInvalidasException;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class AuthService {

    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final String hashParaQuemNaoExiste;

    public AuthService(
            EmpresaRepository empresas,
            UsuarioRepository usuarios,
            PasswordEncoder passwordEncoder,
            TokenService tokenService) {
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        // hash de uma senha qualquer, só pra gastar o mesmo tempo de BCrypt quando a empresa ou o e-mail não existem
        this.hashParaQuemNaoExiste = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Empresa inexistente, e-mail inexistente, usuário inativo e senha errada dão exatamente a mesma resposta,
     * e todos passam pela conferência do BCrypt. Quem tenta não descobre o que existe.
     */
    public TokenResponse login(LoginRequest request) {
        Optional<Usuario> encontrado = empresas.findByCodigo(Textos.normalizar(request.codigoEmpresa()))
                .map(Empresa::getId)
                .flatMap(empresaId -> usuarios.findByEmpresaIdAndEmail(empresaId, Textos.normalizar(request.email())))
                .filter(Usuario::isAtivo);

        String hash = encontrado.map(Usuario::getSenhaHash).orElse(hashParaQuemNaoExiste);
        // ninguém consegue cadastrar senha acima de 72 bytes, então uma dessas só pode estar errada
        boolean senhaConfere = Senhas.cabeNoBcrypt(request.senha()) && passwordEncoder.matches(request.senha(), hash);
        if (encontrado.isEmpty() || !senhaConfere) {
            throw new CredenciaisInvalidasException();
        }
        return tokenService.emitir(encontrado.get());
    }
}
