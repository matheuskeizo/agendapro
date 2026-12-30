package com.matheus.agendapro.profissional.service;

import static com.matheus.agendapro.ModelosDeTeste.profissional;
import static com.matheus.agendapro.ModelosDeTeste.servico;
import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.profissional.dto.ProfissionalRequest;
import com.matheus.agendapro.profissional.dto.ProfissionalResponse;
import com.matheus.agendapro.profissional.dto.ServicosDoProfissionalRequest;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.model.ProfissionalServico;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.profissional.repository.ProfissionalServicoRepository;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ProfissionalServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T13:00:00Z");
    private static final Long EMPRESA_ID = 3L;

    @Mock
    private ProfissionalRepository profissionais;

    @Mock
    private ProfissionalServicoRepository vinculos;

    @Mock
    private ServicoRepository servicos;

    @Mock
    private UsuarioRepository usuarios;

    @Captor
    private ArgumentCaptor<List<ProfissionalServico>> removidos;

    @Captor
    private ArgumentCaptor<List<ProfissionalServico>> adicionados;

    private ProfissionalService service;

    @BeforeEach
    void configurar() {
        service = new ProfissionalService(profissionais, vinculos, servicos, usuarios, Clock.fixed(AGORA, ZoneOffset.UTC),
                mock(AuditoriaService.class));
    }

    // ---------- cadastrar ----------

    @Test
    void deveCadastrarProfissionalSemLogin() {
        simularGravacaoComId(10L);

        ProfissionalResponse resposta = service.cadastrar(EMPRESA_ID, new ProfissionalRequest("  Bia Lima ", null, null));

        ArgumentCaptor<Profissional> salvo = ArgumentCaptor.forClass(Profissional.class);
        verify(profissionais).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(salvo.getValue().getNome()).isEqualTo("Bia Lima");
        assertThat(salvo.getValue().getUsuarioId()).isNull();
        assertThat(salvo.getValue().isAtivo()).isTrue();
        assertThat(salvo.getValue().getCriadoEm()).isEqualTo(AGORA);
        assertThat(resposta.id()).isEqualTo(10L);
        assertThat(resposta.servicoIds()).isEmpty();
        verify(usuarios, never()).findByIdAndEmpresaId(any(), any());
    }

    @Test
    void deveCadastrarLigadoAUmUsuarioDaMesmaEmpresaComPapelProfissional() {
        when(usuarios.findByIdAndEmpresaId(21L, EMPRESA_ID))
                .thenReturn(Optional.of(usuario(21L, EMPRESA_ID, "bia@email.com", "hash", Papel.PROFISSIONAL)));
        when(profissionais.findByUsuarioIdAndEmpresaId(21L, EMPRESA_ID)).thenReturn(Optional.empty());
        simularGravacaoComId(10L);

        ProfissionalResponse resposta = service.cadastrar(EMPRESA_ID, new ProfissionalRequest("Bia", 21L, null));

        assertThat(resposta.usuarioId()).isEqualTo(21L);
    }

    @Test
    void deveRecusarUsuarioQueNaoExisteNaEmpresa() {
        when(usuarios.findByIdAndEmpresaId(21L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, new ProfissionalRequest("Bia", 21L, null)))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("usuário");

        verify(profissionais, never()).saveAndFlush(any());
    }

    @Test
    void deveRecusarUsuarioQueNaoTemPapelProfissional() {
        for (Papel papel : new Papel[] {Papel.ADMIN, Papel.RECEPCAO, Papel.CLIENTE}) {
            when(usuarios.findByIdAndEmpresaId(21L, EMPRESA_ID))
                    .thenReturn(Optional.of(usuario(21L, EMPRESA_ID, "x@email.com", "hash", papel)));

            assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, new ProfissionalRequest("Bia", 21L, null)))
                    .as("papel %s", papel)
                    .isInstanceOf(ParametroInvalidoException.class)
                    .hasMessageContaining("PROFISSIONAL");
        }

        verify(profissionais, never()).saveAndFlush(any());
    }

    @Test
    void deveRecusarUsuarioJaLigadoAOutroProfissional() {
        when(usuarios.findByIdAndEmpresaId(21L, EMPRESA_ID))
                .thenReturn(Optional.of(usuario(21L, EMPRESA_ID, "bia@email.com", "hash", Papel.PROFISSIONAL)));
        when(profissionais.findByUsuarioIdAndEmpresaId(21L, EMPRESA_ID))
                .thenReturn(Optional.of(profissional(7L, EMPRESA_ID, "Outra", 21L)));

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, new ProfissionalRequest("Bia", 21L, null)))
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo())
                .isEqualTo("USUARIO_JA_VINCULADO");
    }

    @Test
    void deveTraduzirACorridaDoIndiceUnicoDoUsuarioParaConflito() {
        when(profissionais.saveAndFlush(any(Profissional.class)))
                .thenThrow(new DataIntegrityViolationException("violates unique constraint \"uk_profissional_usuario\""));

        assertThatThrownBy(() -> service.cadastrar(EMPRESA_ID, new ProfissionalRequest("Bia", null, null)))
                .isInstanceOf(ConflitoException.class);
    }

    // ---------- atualizar ----------

    @Test
    void deveDeixarOProfissionalManterOProprioUsuarioNaAtualizacao() {
        Profissional existente = profissional(10L, EMPRESA_ID, "Bia", 21L);
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(usuarios.findByIdAndEmpresaId(21L, EMPRESA_ID))
                .thenReturn(Optional.of(usuario(21L, EMPRESA_ID, "bia@email.com", "hash", Papel.PROFISSIONAL)));
        when(profissionais.findByUsuarioIdAndEmpresaId(21L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(profissionais.saveAndFlush(existente)).thenReturn(existente);
        when(vinculos.findByEmpresaIdAndProfissionalId(EMPRESA_ID, 10L)).thenReturn(List.of());

        ProfissionalResponse resposta = service.atualizar(EMPRESA_ID, 10L, new ProfissionalRequest("Bia Lima", 21L, null));

        assertThat(resposta.nome()).isEqualTo("Bia Lima");
        assertThat(resposta.usuarioId()).isEqualTo(21L);
    }

    @Test
    void deveDesligarOLoginQuandoOUsuarioIdVemNulo() {
        Profissional existente = profissional(10L, EMPRESA_ID, "Bia", 21L);
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(profissionais.saveAndFlush(existente)).thenReturn(existente);
        when(vinculos.findByEmpresaIdAndProfissionalId(EMPRESA_ID, 10L)).thenReturn(List.of());

        ProfissionalResponse resposta = service.atualizar(EMPRESA_ID, 10L, new ProfissionalRequest("Bia", null, null));

        assertThat(resposta.usuarioId()).isNull();
    }

    @Test
    void deveInativarSemApagar() {
        Profissional existente = profissional(10L, EMPRESA_ID, "Bia", null);
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(existente));
        when(profissionais.saveAndFlush(existente)).thenReturn(existente);
        when(vinculos.findByEmpresaIdAndProfissionalId(EMPRESA_ID, 10L)).thenReturn(List.of());

        ProfissionalResponse resposta = service.atualizar(EMPRESA_ID, 10L, new ProfissionalRequest("Bia", null, false));

        assertThat(resposta.ativo()).isFalse();
        verify(profissionais, never()).delete(any());
    }

    @Test
    void deveDarNaoEncontradoAoAtualizarProfissionalDeOutraEmpresa() {
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.atualizar(EMPRESA_ID, 10L, new ProfissionalRequest("Bia", null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(profissionais, never()).saveAndFlush(any());
    }

    // ---------- listar e buscar ----------

    @Test
    void deveListarComOsServicosDeCadaProfissionalEmUmaConsultaSo() {
        Profissional bia = profissional(10L, EMPRESA_ID, "Bia", null);
        Profissional caio = profissional(11L, EMPRESA_ID, "Caio", null);
        when(profissionais.findByEmpresaId(eq(EMPRESA_ID), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(bia, caio)));
        when(vinculos.findByEmpresaIdAndProfissionalIdIn(eq(EMPRESA_ID), anyCollection())).thenReturn(List.of(
                new ProfissionalServico(EMPRESA_ID, 10L, 9L),
                new ProfissionalServico(EMPRESA_ID, 10L, 4L),
                new ProfissionalServico(EMPRESA_ID, 11L, 4L)));

        PaginaResponse<ProfissionalResponse> pagina = service.listar(EMPRESA_ID, null, 0, 20);

        assertThat(pagina.conteudo()).extracting(ProfissionalResponse::servicoIds)
                .containsExactly(List.of(4L, 9L), List.of(4L));
        verify(vinculos).findByEmpresaIdAndProfissionalIdIn(eq(EMPRESA_ID), anyCollection());
    }

    @Test
    void naoDeveConsultarVinculosQuandoAPaginaVemVazia() {
        when(profissionais.findByEmpresaIdAndAtivo(eq(EMPRESA_ID), eq(true), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        PaginaResponse<ProfissionalResponse> pagina = service.listar(EMPRESA_ID, true, 0, 20);

        assertThat(pagina.conteudo()).isEmpty();
        verify(vinculos, never()).findByEmpresaIdAndProfissionalIdIn(any(), any());
    }

    @Test
    void deveBuscarComOsServicosOrdenados() {
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID))
                .thenReturn(Optional.of(profissional(10L, EMPRESA_ID, "Bia", null)));
        when(vinculos.findByEmpresaIdAndProfissionalId(EMPRESA_ID, 10L)).thenReturn(List.of(
                new ProfissionalServico(EMPRESA_ID, 10L, 9L), new ProfissionalServico(EMPRESA_ID, 10L, 4L)));

        assertThat(service.buscar(EMPRESA_ID, 10L).servicoIds()).containsExactly(4L, 9L);
    }

    @Test
    void deveRecusarPaginacaoInvalida() {
        assertThatThrownBy(() -> service.listar(EMPRESA_ID, null, -1, 20))
                .isInstanceOf(ParametroInvalidoException.class);
    }

    // ---------- definir serviços ----------

    @Test
    void deveGravarSoADiferencaDosServicos() {
        Profissional bia = profissional(10L, EMPRESA_ID, "Bia", null);
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(bia));
        when(servicos.findByEmpresaIdAndIdIn(eq(EMPRESA_ID), anyCollection())).thenReturn(List.of(
                servico(2L, EMPRESA_ID, "B", 30, "10"), servico(3L, EMPRESA_ID, "C", 30, "10")));
        when(vinculos.findByEmpresaIdAndProfissionalId(EMPRESA_ID, 10L)).thenReturn(List.of(
                new ProfissionalServico(EMPRESA_ID, 10L, 1L), new ProfissionalServico(EMPRESA_ID, 10L, 2L)));

        ProfissionalResponse resposta = service.definirServicos(
                EMPRESA_ID, 10L, new ServicosDoProfissionalRequest(List.of(3L, 2L, 3L)));

        verify(vinculos).deleteAll(removidos.capture());
        assertThat(removidos.getValue()).extracting(ProfissionalServico::getServicoId).containsExactly(1L);
        verify(vinculos).saveAll(adicionados.capture());
        assertThat(adicionados.getValue()).extracting(ProfissionalServico::getServicoId).containsExactly(3L);
        assertThat(adicionados.getValue()).extracting(ProfissionalServico::getEmpresaId).containsOnly(EMPRESA_ID);
        assertThat(resposta.servicoIds()).containsExactly(2L, 3L);
    }

    @Test
    void deveAceitarListaVaziaParaTirarTodosOsServicos() {
        Profissional bia = profissional(10L, EMPRESA_ID, "Bia", null);
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(bia));
        when(vinculos.findByEmpresaIdAndProfissionalId(EMPRESA_ID, 10L))
                .thenReturn(List.of(new ProfissionalServico(EMPRESA_ID, 10L, 1L)));

        ProfissionalResponse resposta = service.definirServicos(
                EMPRESA_ID, 10L, new ServicosDoProfissionalRequest(List.of()));

        verify(vinculos).deleteAll(removidos.capture());
        assertThat(removidos.getValue()).hasSize(1);
        assertThat(resposta.servicoIds()).isEmpty();
        verify(servicos, never()).findByEmpresaIdAndIdIn(any(), any());
    }

    @Test
    void deveRecusarServicoQueNaoEDaEmpresa() {
        Profissional bia = profissional(10L, EMPRESA_ID, "Bia", null);
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.of(bia));
        // o id 99 é de outra empresa: a consulta filtrada pela empresa devolve só um dos dois
        when(servicos.findByEmpresaIdAndIdIn(eq(EMPRESA_ID), anyCollection()))
                .thenReturn(List.of(servico(2L, EMPRESA_ID, "B", 30, "10")));

        assertThatThrownBy(() -> service.definirServicos(
                EMPRESA_ID, 10L, new ServicosDoProfissionalRequest(List.of(2L, 99L))))
                .isInstanceOf(ParametroInvalidoException.class);

        verify(vinculos, never()).deleteAll(anyList());
        verify(vinculos, never()).saveAll(anyList());
    }

    @Test
    void deveDarNaoEncontradoAoDefinirServicosDeProfissionalDeOutraEmpresa() {
        when(profissionais.findByIdAndEmpresaId(10L, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.definirServicos(
                EMPRESA_ID, 10L, new ServicosDoProfissionalRequest(List.of(2L))))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(servicos, never()).findByEmpresaIdAndIdIn(any(), any());
    }

    private void simularGravacaoComId(Long id) {
        when(profissionais.saveAndFlush(any(Profissional.class))).thenAnswer(chamada -> {
            Profissional profissional = chamada.getArgument(0);
            ReflectionTestUtils.setField(profissional, "id", id);
            return profissional;
        });
    }
}
