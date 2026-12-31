package com.matheus.agendapro.agenda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.ModelosDeTeste;
import com.matheus.agendapro.agenda.dto.BloqueioRequest;
import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.model.Bloqueio;
import com.matheus.agendapro.agenda.repository.BloqueioRepository;
import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;
import com.matheus.agendapro.agendamento.repository.AgendamentoRepository;
import com.matheus.agendapro.agendamento.service.EsperaService;
import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class BloqueioServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-16T13:00:00Z");
    private static final Long EMPRESA_ID = 3L;
    private static final Long PROFISSIONAL_ID = 10L;
    private static final UsuarioLogado ADMIN = new UsuarioLogado(1L, EMPRESA_ID, Papel.ADMIN);

    @Mock
    private BloqueioRepository bloqueios;

    @Mock
    private AgendamentoRepository agendamentos;

    @Mock
    private ProfissionalRepository profissionais;

    @Mock
    private AcessoAoProfissional acesso;

    private BloqueioService service;

    @BeforeEach
    void configurar() {
        service = new BloqueioService(bloqueios, agendamentos, profissionais, acesso, Clock.fixed(AGORA, ZoneOffset.UTC),
                mock(AuditoriaService.class), mock(EsperaService.class));
        lenient().when(acesso.exigirEscritaNaAgenda(any(), eq(PROFISSIONAL_ID)))
                .thenReturn(ModelosDeTeste.profissional(PROFISSIONAL_ID, EMPRESA_ID, "Bia Lima", null));
    }

    // ---------- listar ----------

    @Test
    void deveListarOsBloqueiosOrdenadosPeloInicio() {
        Bloqueio ferias = bloqueio(4L, "2026-12-24T03:00:00Z", "2026-12-27T03:00:00Z", "Férias");
        when(bloqueios.findByEmpresaIdAndProfissionalId(eq(EMPRESA_ID), eq(PROFISSIONAL_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(ferias)));

        PaginaResponse<BloqueioResponse> pagina = service.listar(ADMIN, PROFISSIONAL_ID, null, null, 0, 50);

        ArgumentCaptor<Pageable> pedido = ArgumentCaptor.forClass(Pageable.class);
        verify(bloqueios).findByEmpresaIdAndProfissionalId(eq(EMPRESA_ID), eq(PROFISSIONAL_ID), pedido.capture());
        assertThat(pedido.getValue().getSort().toString()).isEqualTo("inicio: ASC,id: ASC");
        verify(acesso).exigirLeituraDaAgenda(ADMIN, PROFISSIONAL_ID);
        assertThat(pagina.conteudo()).extracting(BloqueioResponse::motivo).containsExactly("Férias");
    }

    @Test
    void naoDeveListarQuandoOAcessoENegado() {
        UsuarioLogado cliente = new UsuarioLogado(30L, EMPRESA_ID, Papel.CLIENTE);
        when(acesso.exigirLeituraDaAgenda(cliente, PROFISSIONAL_ID)).thenThrow(new AccessDeniedException("não"));

        assertThatThrownBy(() -> service.listar(cliente, PROFISSIONAL_ID, null, null, 0, 50))
                .isInstanceOf(AccessDeniedException.class);

        verify(bloqueios, never()).findByEmpresaIdAndProfissionalId(any(), any(), any());
    }

    // ---------- cadastrar ----------

    @Test
    void deveCadastrarGuardandoOInstanteEmUtcIndependenteDoFusoInformado() {
        simularGravacaoComId(4L);
        OffsetDateTime inicio = OffsetDateTime.parse("2026-12-20T09:00:00-03:00");
        OffsetDateTime fim = OffsetDateTime.parse("2026-12-20T18:00:00-03:00");

        BloqueioResponse resposta = service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(inicio, fim, "Consulta"));

        ArgumentCaptor<Bloqueio> salvo = ArgumentCaptor.forClass(Bloqueio.class);
        verify(bloqueios).save(salvo.capture());
        assertThat(salvo.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(salvo.getValue().getProfissionalId()).isEqualTo(PROFISSIONAL_ID);
        assertThat(salvo.getValue().getInicio()).isEqualTo(Instant.parse("2026-12-20T12:00:00Z"));
        assertThat(salvo.getValue().getFim()).isEqualTo(Instant.parse("2026-12-20T21:00:00Z"));
        assertThat(salvo.getValue().getCriadoEm()).isEqualTo(AGORA);
        assertThat(resposta.id()).isEqualTo(4L);
        verify(acesso).exigirEscritaNaAgenda(ADMIN, PROFISSIONAL_ID);
    }

    @Test
    void deveTratarFusosDiferentesComoOMesmoInstante() {
        simularGravacaoComId(4L);
        OffsetDateTime fim = OffsetDateTime.parse("2026-12-20T18:00:00-03:00");

        service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(OffsetDateTime.parse("2026-12-20T12:00:00Z"), fim, null));
        service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(OffsetDateTime.parse("2026-12-20T09:00:00-03:00"), fim, null));

        ArgumentCaptor<Bloqueio> salvos = ArgumentCaptor.forClass(Bloqueio.class);
        verify(bloqueios, times(2)).save(salvos.capture());
        assertThat(salvos.getAllValues()).extracting(Bloqueio::getInicio)
                .containsOnly(Instant.parse("2026-12-20T12:00:00Z"));
    }

    @Test
    void deveGuardarMotivoSemEspacosENuloQuandoVemEmBrancoOuAusente() {
        simularGravacaoComId(4L);
        OffsetDateTime inicio = OffsetDateTime.parse("2026-12-20T09:00:00-03:00");
        OffsetDateTime fim = OffsetDateTime.parse("2026-12-20T10:00:00-03:00");

        service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(inicio, fim, "  Dentista  "));
        service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(inicio, fim, "   "));
        service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(inicio, fim, null));

        ArgumentCaptor<Bloqueio> salvos = ArgumentCaptor.forClass(Bloqueio.class);
        verify(bloqueios, times(3)).save(salvos.capture());
        assertThat(salvos.getAllValues()).extracting(Bloqueio::getMotivo).containsExactly("Dentista", null, null);
    }

    @Test
    void deveRecusarInicioIgualOuPosteriorAoFim() {
        OffsetDateTime hora = OffsetDateTime.parse("2026-12-20T09:00:00-03:00");

        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(hora, hora, null)))
                .isInstanceOf(ParametroInvalidoException.class);
        assertThatThrownBy(() -> service.cadastrar(
                ADMIN, PROFISSIONAL_ID, new BloqueioRequest(hora.plusHours(1), hora, null)))
                .isInstanceOf(ParametroInvalidoException.class);

        verify(bloqueios, never()).save(any());
    }

    @Test
    void deveTravarOProfissionalAntesDeProcurarAgendamentosERecusarSeHouver() {
        OffsetDateTime inicio = OffsetDateTime.parse("2026-12-20T09:00:00-03:00");
        OffsetDateTime fim = OffsetDateTime.parse("2026-12-20T10:00:00-03:00");
        when(agendamentos.existsByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
                EMPRESA_ID, PROFISSIONAL_ID, StatusDoAgendamento.CANCELADO, fim.toInstant(), inicio.toInstant()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, new BloqueioRequest(inicio, fim, null)))
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo())
                .isEqualTo("BLOQUEIO_SOBRE_AGENDAMENTO");

        InOrder ordem = inOrder(profissionais, agendamentos);
        ordem.verify(profissionais).travarParaBloquear(PROFISSIONAL_ID, EMPRESA_ID);
        ordem.verify(agendamentos).existsByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
                any(), any(), any(), any(), any());
        verify(bloqueios, never()).save(any());
    }

    @Test
    void naoDeveCadastrarQuandoOAcessoENegado() {
        UsuarioLogado colega = new UsuarioLogado(22L, EMPRESA_ID, Papel.PROFISSIONAL);
        when(acesso.exigirEscritaNaAgenda(colega, PROFISSIONAL_ID)).thenThrow(new AccessDeniedException("não é sua agenda"));
        OffsetDateTime hora = OffsetDateTime.parse("2026-12-20T09:00:00-03:00");

        assertThatThrownBy(() -> service.cadastrar(
                colega, PROFISSIONAL_ID, new BloqueioRequest(hora, hora.plusHours(1), null)))
                .isInstanceOf(AccessDeniedException.class);

        verify(bloqueios, never()).save(any());
    }

    // ---------- remover ----------

    @Test
    void deveRemoverOBloqueioDoProfissionalNaEmpresaDoToken() {
        Bloqueio bloqueio = bloqueio(4L, "2026-12-24T03:00:00Z", "2026-12-27T03:00:00Z", null);
        when(bloqueios.findByIdAndProfissionalIdAndEmpresaId(4L, PROFISSIONAL_ID, EMPRESA_ID))
                .thenReturn(Optional.of(bloqueio));

        service.remover(ADMIN, PROFISSIONAL_ID, 4L);

        verify(acesso).exigirEscritaNaAgenda(ADMIN, PROFISSIONAL_ID);
        verify(bloqueios).delete(bloqueio);
    }

    @Test
    void deveDarNaoEncontradoQuandoOBloqueioNaoEDesteProfissionalNemDestaEmpresa() {
        when(bloqueios.findByIdAndProfissionalIdAndEmpresaId(4L, PROFISSIONAL_ID, EMPRESA_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(ADMIN, PROFISSIONAL_ID, 4L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("BLOQUEIO_NAO_ENCONTRADO");

        verify(bloqueios, never()).delete(any());
    }

    @Test
    void naoDeveRemoverQuandoOAcessoENegado() {
        UsuarioLogado colega = new UsuarioLogado(22L, EMPRESA_ID, Papel.PROFISSIONAL);
        when(acesso.exigirEscritaNaAgenda(colega, PROFISSIONAL_ID)).thenThrow(new AccessDeniedException("não é sua agenda"));

        assertThatThrownBy(() -> service.remover(colega, PROFISSIONAL_ID, 4L))
                .isInstanceOf(AccessDeniedException.class);

        verify(bloqueios, never()).delete(any());
    }

    // ---------- apoio ----------

    private void simularGravacaoComId(Long id) {
        when(bloqueios.save(any(Bloqueio.class))).thenAnswer(chamada -> {
            Bloqueio bloqueio = chamada.getArgument(0);
            ReflectionTestUtils.setField(bloqueio, "id", id);
            return bloqueio;
        });
    }

    private static Bloqueio bloqueio(Long id, String inicio, String fim, String motivo) {
        Bloqueio bloqueio = new Bloqueio(
                EMPRESA_ID, PROFISSIONAL_ID, Instant.parse(inicio), Instant.parse(fim), motivo, AGORA);
        ReflectionTestUtils.setField(bloqueio, "id", id);
        return bloqueio;
    }
}
