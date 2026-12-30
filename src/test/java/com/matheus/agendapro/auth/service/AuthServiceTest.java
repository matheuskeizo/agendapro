package com.matheus.agendapro.auth.service;

import static com.matheus.agendapro.ModelosDeTeste.empresa;
import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.dto.LoginRequest;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.excecao.CredenciaisInvalidasException;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SENHA = "senha-forte-123";
    private static final Long EMPRESA_ID = 3L;

    @Mock
    private EmpresaRepository empresas;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private TokenService tokenService;

    private PasswordEncoder encoder;
    private AuthService service;

    @BeforeEach
    void configurar() {
        encoder = spy(new BCryptPasswordEncoder(4));
        service = new AuthService(empresas, usuarios, encoder, tokenService, mock(LimiteDeTentativas.class),
                mock(AuditoriaService.class));
        // o construtor gera um hash de mentira; o que interessa aos testes é o que acontece no login
        clearInvocations(encoder);
    }

    @Test
    void deveEmitirTokenQuandoEmpresaEmailESenhaConferem() {
        Usuario ana = usuarioAtivo();
        TokenResponse token = new TokenResponse("Bearer", "jwt", 3600);
        empresaExiste();
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ana@email.com")).thenReturn(Optional.of(ana));
        when(tokenService.emitir(ana)).thenReturn(token);

        assertThat(service.login(new LoginRequest("studio-aurora", "ana@email.com", SENHA))).isSameAs(token);
    }

    @Test
    void deveNormalizarCodigoEEmailAntesDeProcurar() {
        Usuario ana = usuarioAtivo();
        TokenResponse token = new TokenResponse("Bearer", "jwt", 3600);
        empresaExiste();
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ana@email.com")).thenReturn(Optional.of(ana));
        when(tokenService.emitir(ana)).thenReturn(token);

        assertThat(service.login(new LoginRequest("  Studio-AURORA ", " Ana@Email.COM ", SENHA))).isSameAs(token);
    }

    @Test
    void deveRecusarSenhaIncorreta() {
        // o usuário é montado antes do when(): o encoder é um spy, e chamá-lo no meio de um stubbing quebra o Mockito
        Usuario ana = usuarioAtivo();
        empresaExiste();
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ana@email.com")).thenReturn(Optional.of(ana));

        assertThatThrownBy(() -> service.login(new LoginRequest("studio-aurora", "ana@email.com", "senha-errada-999")))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verifyNoInteractions(tokenService);
    }

    @Test
    void deveRecusarEmpresaInexistenteSemProcurarUsuariosEGastandoOMesmoTempoDeBcrypt() {
        when(empresas.findByCodigo("nao-existe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nao-existe", "ana@email.com", SENHA)))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verifyNoInteractions(usuarios, tokenService);
        verify(encoder).matches(eq(SENHA), anyString());
    }

    @Test
    void deveRecusarEmailInexistenteGastandoOMesmoTempoDeBcrypt() {
        empresaExiste();
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ninguem@email.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("studio-aurora", "ninguem@email.com", SENHA)))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verifyNoInteractions(tokenService);
        verify(encoder).matches(eq(SENHA), anyString());
    }

    @Test
    void deveRecusarUsuarioInativoMesmoComASenhaCerta() {
        Usuario ana = usuarioAtivo();
        ReflectionTestUtils.setField(ana, "ativo", false);
        empresaExiste();
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ana@email.com")).thenReturn(Optional.of(ana));

        assertThatThrownBy(() -> service.login(new LoginRequest("studio-aurora", "ana@email.com", SENHA)))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verifyNoInteractions(tokenService);
        // a conferência roda contra o hash de mentira, nunca contra o da pessoa inativa
        ArgumentCaptor<String> hashUsado = ArgumentCaptor.forClass(String.class);
        verify(encoder).matches(eq(SENHA), hashUsado.capture());
        assertThat(hashUsado.getValue()).isNotEqualTo(ana.getSenhaHash());
    }

    @Test
    void deveDarAMesmaRespostaParaEmpresaEmailSenhaEInativo() {
        Usuario ana = usuarioAtivo();
        Usuario inativo = usuarioAtivo();
        ReflectionTestUtils.setField(inativo, "ativo", false);
        when(empresas.findByCodigo("studio-aurora")).thenReturn(Optional.of(empresa(EMPRESA_ID, "studio-aurora")));
        when(empresas.findByCodigo("nao-existe")).thenReturn(Optional.empty());
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ana@email.com")).thenReturn(Optional.of(ana));
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "inativo@email.com")).thenReturn(Optional.of(inativo));
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ninguem@email.com")).thenReturn(Optional.empty());

        String empresaErrada = mensagemDoErro(new LoginRequest("nao-existe", "ana@email.com", SENHA));
        String emailErrado = mensagemDoErro(new LoginRequest("studio-aurora", "ninguem@email.com", SENHA));
        String senhaErrada = mensagemDoErro(new LoginRequest("studio-aurora", "ana@email.com", "senha-errada-999"));
        String inativoComSenhaCerta = mensagemDoErro(new LoginRequest("studio-aurora", "inativo@email.com", SENHA));

        assertThat(empresaErrada).isEqualTo(emailErrado).isEqualTo(senhaErrada).isEqualTo(inativoComSenhaCerta);
    }

    @Test
    void deveRecusarSenhaComMaisDe72BytesSemChamarOBcrypt() {
        Usuario ana = usuarioAtivo();
        empresaExiste();
        when(usuarios.findByEmpresaIdAndEmail(EMPRESA_ID, "ana@email.com")).thenReturn(Optional.of(ana));

        assertThatThrownBy(() -> service.login(new LoginRequest("studio-aurora", "ana@email.com", "é".repeat(40))))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verify(encoder, never()).matches(any(), any());
        verifyNoInteractions(tokenService);
    }

    private String mensagemDoErro(LoginRequest request) {
        Throwable erro = catchThrowable(() -> service.login(request));
        assertThat(erro).isInstanceOf(CredenciaisInvalidasException.class);
        return erro.getMessage();
    }

    private void empresaExiste() {
        when(empresas.findByCodigo("studio-aurora")).thenReturn(Optional.of(empresa(EMPRESA_ID, "studio-aurora")));
    }

    private Usuario usuarioAtivo() {
        return usuario(1L, EMPRESA_ID, "ana@email.com", encoder.encode(SENHA), Papel.ADMIN);
    }
}
