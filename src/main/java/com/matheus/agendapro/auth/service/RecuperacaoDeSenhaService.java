package com.matheus.agendapro.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.dto.EsqueciASenhaRequest;
import com.matheus.agendapro.auth.dto.NovaSenhaRequest;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.notificacao.service.NotificacaoService;
import com.matheus.agendapro.shared.Senhas;
import com.matheus.agendapro.shared.Textos;
import com.matheus.agendapro.shared.excecao.LinkDeSenhaInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class RecuperacaoDeSenhaService {

    private static final int PEDIDOS_POR_CONTA = 3;

    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final CodigoDeSenha codigos;
    private final NotificacaoService notificacoes;
    private final PasswordEncoder encoder;
    private final LimiteDeTentativas limite;
    private final AuditoriaService auditoria;

    public RecuperacaoDeSenhaService(
            EmpresaRepository empresas,
            UsuarioRepository usuarios,
            CodigoDeSenha codigos,
            NotificacaoService notificacoes,
            PasswordEncoder encoder,
            LimiteDeTentativas limite,
            AuditoriaService auditoria) {
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.notificacoes = notificacoes;
        this.encoder = encoder;
        this.limite = limite;
        this.auditoria = auditoria;
    }

    /** Não devolve nada nem falha quando a conta não existe: a resposta não pode revelar quem é cliente. */
    @Transactional
    public void pedir(EsqueciASenhaRequest request) {
        String codigoEmpresa = Textos.normalizar(request.codigoEmpresa());
        String email = Textos.normalizar(request.email());
        limite.contar("esqueci:" + codigoEmpresa + ":" + email, PEDIDOS_POR_CONTA);
        empresas.findByCodigo(codigoEmpresa).ifPresent(empresa ->
                usuarios.findByEmpresaIdAndEmail(empresa.getId(), email)
                        .filter(Usuario::isAtivo)
                        .ifPresent(usuario -> notificacoes.enviarLinkDeSenha(usuario, empresa, codigos.emitir(usuario))));
    }

    @Transactional
    public void trocar(NovaSenhaRequest request) {
        CodigoDeSenha.Conteudo codigo = codigos.ler(request.codigo());
        Usuario usuario = usuarios.findByIdAndEmpresaId(codigo.usuarioId(), codigo.empresaId())
                .filter(Usuario::isAtivo)
                .filter(u -> u.getVersaoDaSessao() == codigo.versaoDaSessao())
                .orElseThrow(LinkDeSenhaInvalidoException::new);
        Senhas.validarTamanho(request.novaSenha());
        usuario.trocarSenha(encoder.encode(request.novaSenha()));
        auditoria.registrar(usuario.getEmpresaId(), usuario.getId(), "Criou uma senha nova pelo link do e-mail");
        // quem provou ser dono do e-mail não precisa esperar o fim do bloqueio que outra pessoa pode ter causado
        Empresa empresa = empresas.findById(usuario.getEmpresaId()).orElseThrow(RecursoNaoEncontradoException::empresa);
        limite.zerar(AuthService.chaveDaConta(empresa.getCodigo(), usuario.getEmail()));
    }
}
