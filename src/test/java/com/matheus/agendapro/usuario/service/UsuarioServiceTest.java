package com.matheus.agendapro.usuario.service;

import static com.matheus.agendapro.ModelosDeTeste.empresa;
import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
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

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-15T13:00:00Z");
    private static final Long EMPRESA_ID = 3L;
    private static final String SENHA = "senha-forte-123";

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private EmpresaRepository empresas;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UsuarioService service;

    @BeforeEach
    void configurar() {
        service = new UsuarioService(usuarios, empresas, encoder, Clock.fixed(AGORA, ZoneOffset.UTC),
                mock(AuditoriaService.class));
    }

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"PROFISSIONAL", "RECEPCAO"})
    void deveCadastrarProfissionalERecepcaoNaEmpresaInformada(Papel papel) {
        simularGravacaoComId(20L);

        UsuarioResponse resposta = service.cadastrar(EMPRESA_ID, request(" Bia Lima ", "Bia@Email.com", papel));

        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(salvo.getValue().getNome()).isEqualTo("Bia Lima");
        assertThat(salvo.getValue().getEmail()).isEqualTo("bia@email.com");
        assertThat(salvo.getValue().getPapel()).isEqualTo(papel);
        assertThat(salvo.getValue().getCriadoEm()).isEqualTo(AGORA);
        assertThat(salvo.getValue().isAtivo()).isTrue();
        assertThat(resposta.id()).isEqualTo(20L);
        assertThat(resposta.papel()).isEqualTo(papel);
    }

    @Test
    void deveGuardarSomenteOHashDaSenha() {
        simularGravacaoComId(20L);

        UsuarioResponse resposta = service.cadastrar(EMPRESA_ID, request("Bia", "bia@email.com", Papel.RECEPCAO));

        ArgumentCaptor<Usuario> salvo = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getSenhaHash()).startsWith("$2").isNotEqualTo(SENHA);
        assertThat(encoder.matches(SENHA, salvo.getValue().getSenhaHash())).isTrue();
        assertThat(resposta.toString()).doesNotContain(salvo.getValue().getSenhaHash());
    }

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"ADMIN", "CLIENTE"})
    void deveRecusarPapeisQueEstaRotaNaoCria(Papel papel) {
        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Bia", "bia@email.com", papel)))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("PROFISSIONAL");

        verifyNoInteractions(usuarios);
    }

    @Test
    void deveRecusarEmailJaCadastradoNaMesmaEmpresa() {
        when(usuarios.existsByEmpresaIdAndEmail(EMPRESA_ID, "bia@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Bia", "BIA@email.com", Papel.RECEPCAO)))
                .isInstanceOf(EmailJaCadastradoException.class);

        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void deveTraduzirACorridaDeDoisCadastrosComOMesmoEmail() {
        when(usuarios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_usuario_empresa_email"));

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request("Bia", "bia@email.com", Papel.RECEPCAO)))
                .isInstanceOf(EmailJaCadastradoException.class);
    }

    @Test
    void deveRecusarSenhaComMaisDe72Bytes() {
        UsuarioRequest request = new UsuarioRequest("Bia", "bia@email.com", "é".repeat(40), Papel.RECEPCAO);

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, request)).isInstanceOf(ParametroInvalidoException.class);

        verifyNoInteractions(usuarios);
    }

    @Test
    void deveListarSoDaEmpresaInformadaOrdenandoPorNomeEId() {
        Usuario ana = usuario(1L, EMPRESA_ID, "ana@email.com", "hash", Papel.ADMIN);
        when(usuarios.findByEmpresaId(eq(EMPRESA_ID), any(Pageable.class)))
                .thenAnswer(chamada -> new PageImpl<>(List.of(ana), chamada.<Pageable>getArgument(1), 41));

        PaginaResponse<UsuarioResponse> pagina = service.listar(EMPRESA_ID, null, 1, 20);

        ArgumentCaptor<Pageable> pedido = ArgumentCaptor.forClass(Pageable.class);
        verify(usuarios).findByEmpresaId(eq(EMPRESA_ID), pedido.capture());
        assertThat(pedido.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pedido.getValue().getPageSize()).isEqualTo(20);
        assertThat(pedido.getValue().getSort()).isEqualTo(Sort.by("nome", "id"));
        assertThat(pagina.conteudo()).extracting(UsuarioResponse::email).containsExactly("ana@email.com");
        assertThat(pagina.pagina()).isEqualTo(1);
        assertThat(pagina.tamanho()).isEqualTo(20);
        assertThat(pagina.totalElementos()).isEqualTo(41);
        assertThat(pagina.totalPaginas()).isEqualTo(3);
    }

    @Test
    void deveRecusarPaginacaoInvalidaAntesDeConsultarOBanco() {
        assertThatThrownBy(() -> service.listar(EMPRESA_ID, null, -1, 20)).isInstanceOf(ParametroInvalidoException.class);
        assertThatThrownBy(() -> service.listar(EMPRESA_ID, null, 0, 101)).isInstanceOf(ParametroInvalidoException.class);

        verifyNoInteractions(usuarios);
    }

    @Test
    void deveMontarOPerfilComOsDadosDaEmpresa() {
        when(usuarios.findByIdAndEmpresaId(7L, EMPRESA_ID))
                .thenReturn(Optional.of(usuario(7L, EMPRESA_ID, "ana@email.com", "hash", Papel.ADMIN)));
        when(empresas.findById(EMPRESA_ID)).thenReturn(Optional.of(empresa(EMPRESA_ID, "studio-aurora")));

        MeResponse perfil = service.perfil(7L, EMPRESA_ID);

        assertThat(perfil.id()).isEqualTo(7L);
        assertThat(perfil.email()).isEqualTo("ana@email.com");
        assertThat(perfil.papel()).isEqualTo(Papel.ADMIN);
        assertThat(perfil.empresa().id()).isEqualTo(EMPRESA_ID);
        assertThat(perfil.empresa().codigo()).isEqualTo("studio-aurora");
        assertThat(perfil.empresa().fusoHorario()).isEqualTo("America/Sao_Paulo");
    }

    @Test
    void deveNaoEncontrarOPerfilDeUsuarioDeOutraEmpresa() {
        when(usuarios.findByIdAndEmpresaId(7L, 99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.perfil(7L, 99L)).isInstanceOf(UsuarioNaoEncontradoException.class);

        verifyNoInteractions(empresas);
    }

    @Test
    void deveNaoEncontrarOPerfilQuandoAEmpresaSumiu() {
        when(usuarios.findByIdAndEmpresaId(7L, EMPRESA_ID))
                .thenReturn(Optional.of(usuario(7L, EMPRESA_ID, "ana@email.com", "hash", Papel.ADMIN)));
        when(empresas.findById(EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.perfil(7L, EMPRESA_ID)).isInstanceOf(UsuarioNaoEncontradoException.class);
    }

    private void simularGravacaoComId(Long id) {
        when(usuarios.saveAndFlush(any(Usuario.class))).thenAnswer(chamada -> {
            Usuario novo = chamada.getArgument(0);
            ReflectionTestUtils.setField(novo, "id", id);
            return novo;
        });
    }

    private static UsuarioRequest request(String nome, String email, Papel papel) {
        return new UsuarioRequest(nome, email, SENHA, papel);
    }
}
