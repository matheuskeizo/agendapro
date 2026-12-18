package com.matheus.agendapro.empresa.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.empresa.dto.CadastroDeEmpresaRequest;
import com.matheus.agendapro.empresa.dto.EmpresaCriadaResponse;
import com.matheus.agendapro.empresa.model.Empresa;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.excecao.CodigoDeEmpresaEmUsoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class EmpresaServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-15T13:00:00Z");
    private static final String SENHA = "senha-forte-123";

    @Mock
    private EmpresaRepository empresas;

    @Mock
    private UsuarioRepository usuarios;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private EmpresaService service;

    @BeforeEach
    void configurar() {
        service = new EmpresaService(empresas, usuarios, encoder, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    @Test
    void deveCriarAEmpresaEOPrimeiroAdminDela() {
        simularGravacaoComIds();

        EmpresaCriadaResponse resposta = service.cadastrar(requestValido());

        ArgumentCaptor<Empresa> empresa = ArgumentCaptor.forClass(Empresa.class);
        verify(empresas).saveAndFlush(empresa.capture());
        assertThat(empresa.getValue().getCodigo()).isEqualTo("studio-aurora");
        assertThat(empresa.getValue().getNome()).isEqualTo("Studio Aurora");
        assertThat(empresa.getValue().getFusoHorario()).isEqualTo("America/Sao_Paulo");
        assertThat(empresa.getValue().getCriadaEm()).isEqualTo(AGORA);

        ArgumentCaptor<Usuario> admin = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(admin.capture());
        assertThat(admin.getValue().getEmpresaId()).isEqualTo(1L);
        assertThat(admin.getValue().getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(admin.getValue().getNome()).isEqualTo("Ana Souza");
        assertThat(admin.getValue().isAtivo()).isTrue();

        assertThat(resposta.empresa().id()).isEqualTo(1L);
        assertThat(resposta.empresa().codigo()).isEqualTo("studio-aurora");
        assertThat(resposta.admin().id()).isEqualTo(10L);
        assertThat(resposta.admin().papel()).isEqualTo(Papel.ADMIN);
    }

    @Test
    void deveGuardarSomenteOHashDaSenhaEOEmailEmMinusculas() {
        simularGravacaoComIds();

        EmpresaCriadaResponse resposta = service.cadastrar(requestComEmail("  Ana@Email.COM "));

        ArgumentCaptor<Usuario> admin = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(admin.capture());
        assertThat(admin.getValue().getEmail()).isEqualTo("ana@email.com");
        assertThat(admin.getValue().getSenhaHash()).startsWith("$2").isNotEqualTo(SENHA);
        assertThat(encoder.matches(SENHA, admin.getValue().getSenhaHash())).isTrue();
        assertThat(resposta.toString()).doesNotContain(admin.getValue().getSenhaHash());
    }

    @Test
    void deveRecusarCodigoJaEmUsoSemGravarNada() {
        when(empresas.existsByCodigo("studio-aurora")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(requestValido()))
                .isInstanceOf(CodigoDeEmpresaEmUsoException.class);

        verify(empresas, never()).saveAndFlush(any());
        verifyNoInteractions(usuarios);
    }

    @Test
    void deveTraduzirACorridaDeDoisCadastrosComOMesmoCodigo() {
        when(empresas.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_empresa_codigo"));

        assertThatThrownBy(() -> service.cadastrar(requestValido()))
                .isInstanceOf(CodigoDeEmpresaEmUsoException.class);

        verifyNoInteractions(usuarios);
    }

    @ParameterizedTest
    @ValueSource(strings = {"+03:00", "GMT+3", "Marte/Olympus", "sao paulo", "america/sao_paulo"})
    void deveRecusarFusoQueNaoSejaUmaRegiaoValida(String fuso) {
        CadastroDeEmpresaRequest request = new CadastroDeEmpresaRequest(
                "Studio Aurora", "studio-aurora", fuso, "Ana Souza", "ana@email.com", SENHA);

        assertThatThrownBy(() -> service.cadastrar(request))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("America/Sao_Paulo");

        verifyNoInteractions(empresas, usuarios);
    }

    @Test
    void deveRecusarSenhaComMaisDe72Bytes() {
        CadastroDeEmpresaRequest request = new CadastroDeEmpresaRequest(
                "Studio Aurora", "studio-aurora", "America/Sao_Paulo", "Ana Souza", "ana@email.com", "é".repeat(40));

        assertThatThrownBy(() -> service.cadastrar(request)).isInstanceOf(ParametroInvalidoException.class);

        verifyNoInteractions(empresas, usuarios);
    }

    private void simularGravacaoComIds() {
        when(empresas.saveAndFlush(any(Empresa.class))).thenAnswer(chamada -> {
            Empresa empresa = chamada.getArgument(0);
            ReflectionTestUtils.setField(empresa, "id", 1L);
            return empresa;
        });
        when(usuarios.save(any(Usuario.class))).thenAnswer(chamada -> {
            Usuario usuario = chamada.getArgument(0);
            ReflectionTestUtils.setField(usuario, "id", 10L);
            return usuario;
        });
    }

    private static CadastroDeEmpresaRequest requestValido() {
        return requestComEmail("ana@email.com");
    }

    private static CadastroDeEmpresaRequest requestComEmail(String email) {
        return new CadastroDeEmpresaRequest(
                " Studio Aurora ", "studio-aurora", "America/Sao_Paulo", " Ana Souza ", email, SENHA);
    }
}
