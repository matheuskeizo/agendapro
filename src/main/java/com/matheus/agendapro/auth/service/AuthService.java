package com.matheus.agendapro.auth.service;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.auth.dto.LoginRequest;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.auth.dto.TrocaDeSenhaRequest;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.Senhas;
import com.matheus.agendapro.shared.Textos;
import com.matheus.agendapro.shared.excecao.CredenciaisInvalidasException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.UsuarioNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class AuthService {

    private static final int ERROS_POR_CONTA = 10;

    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final LimiteDeTentativas limite;
    private final AuditoriaService auditoria;
    private final String hashParaQuemNaoExiste;

    public AuthService(
            EmpresaRepository empresas,
            UsuarioRepository usuarios,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            LimiteDeTentativas limite,
            AuditoriaService auditoria) {
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.limite = limite;
        this.auditoria = auditoria;
        // hash de uma senha qualquer, só pra gastar o mesmo tempo de BCrypt quando a empresa ou o e-mail não existem
        this.hashParaQuemNaoExiste = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * Empresa inexistente, e-mail inexistente, usuário inativo e senha errada dão exatamente a mesma resposta,
     * e todos passam pela conferência do BCrypt. Quem tenta não descobre o que existe.
     */
    public TokenResponse login(LoginRequest request) {
        String codigo = Textos.normalizar(request.codigoEmpresa());
        String email = Textos.normalizar(request.email());
        // conta também o que não existe: um limite só para contas reais revelaria quais são
        String conta = chaveDaConta(codigo, email);
        limite.contar(conta, ERROS_POR_CONTA);
        Optional<Usuario> encontrado = empresas.findByCodigo(codigo)
                .map(Empresa::getId)
                .flatMap(empresaId -> usuarios.findByEmpresaIdAndEmail(empresaId, email))
                .filter(Usuario::isAtivo);

        String hash = encontrado.map(Usuario::getSenhaHash).orElse(hashParaQuemNaoExiste);
        // ninguém consegue cadastrar senha acima de 72 bytes, então uma dessas só pode estar errada
        boolean senhaConfere = Senhas.cabeNoBcrypt(request.senha()) && passwordEncoder.matches(request.senha(), hash);
        if (encontrado.isEmpty() || !senhaConfere) {
            throw new CredenciaisInvalidasException();
        }
        limite.zerar(conta);
        return tokenService.emitir(encontrado.get());
    }

    static String chaveDaConta(String codigoEmpresa, String email) {
        return "conta:" + codigoEmpresa + ":" + email;
    }

    /** Pede a senha atual mesmo de quem está logado: um computador esquecido aberto não basta para tomar a conta. */
    @Transactional
    public TokenResponse trocarSenha(UsuarioLogado logado, TrocaDeSenhaRequest request) {
        String conta = "senha:" + logado.id();
        limite.contar(conta, ERROS_POR_CONTA);
        Usuario usuario = usuarios.findByIdAndEmpresaId(logado.id(), logado.empresaId())
                .orElseThrow(UsuarioNaoEncontradoException::new);
        if (!Senhas.cabeNoBcrypt(request.senhaAtual())
                || !passwordEncoder.matches(request.senhaAtual(), usuario.getSenhaHash())) {
            // 400 e não 401: a sessão continua boa, só a senha digitada está errada
            throw new ParametroInvalidoException("A senha atual não confere.");
        }
        Senhas.validarTamanho(request.novaSenha());
        usuario.trocarSenha(passwordEncoder.encode(request.novaSenha()));
        auditoria.registrar("Trocou a própria senha");
        limite.zerar(conta);
        return tokenService.emitir(usuario);
    }
}
