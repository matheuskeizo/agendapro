package com.matheus.agendapro.agendamento.service;

import static com.matheus.agendapro.ModelosDeTeste.cliente;
import static com.matheus.agendapro.ModelosDeTeste.profissional;
import static com.matheus.agendapro.ModelosDeTeste.servico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.agendamento.dto.AgendamentoRequest;
import com.matheus.agendapro.agendamento.dto.AgendamentoResponse;
import com.matheus.agendapro.agendamento.dto.RemarcacaoRequest;
import com.matheus.agendapro.agendamento.model.Agendamento;
import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;
import com.matheus.agendapro.agendamento.repository.AgendamentoRepository;
import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.cliente.model.Cliente;
import com.matheus.agendapro.cliente.repository.ClienteRepository;
import com.matheus.agendapro.config.AgendamentoProperties;
import com.matheus.agendapro.notificacao.service.NotificacaoService;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {

    private static final Long EMPRESA_ID = 3L;
    private static final Long PROFISSIONAL_ID = 10L;
    private static final Long SERVICO_ID = 5L;
    private static final Long JOANA_ID = 20L;
    private static final Long OUTRO_CLIENTE_ID = 21L;
    private static final Long AGENDAMENTO_ID = 7L;
    private static final Instant INICIO = Instant.parse("2027-01-04T12:00:00Z");
    private static final Duration MEIA_HORA = Duration.ofMinutes(30);

    private static final UsuarioLogado ADMIN = new UsuarioLogado(1L, EMPRESA_ID, Papel.ADMIN);
    private static final UsuarioLogado RECEPCAO = new UsuarioLogado(2L, EMPRESA_ID, Papel.RECEPCAO);
    private static final UsuarioLogado BIA = new UsuarioLogado(22L, EMPRESA_ID, Papel.PROFISSIONAL);
    private static final UsuarioLogado JOANA = new UsuarioLogado(30L, EMPRESA_ID, Papel.CLIENTE);

    @Mock
    private AgendamentoRepository agendamentos;
    @Mock
    private ProfissionalRepository profissionais;
    @Mock
    private ClienteRepository clientes;
    @Mock
    private ServicoRepository servicos;
    @Mock
    private AcessoAoProfissional acesso;
    @Mock
    private DisponibilidadeService disponibilidade;
    @Mock
    private EsperaService espera;
    @Mock
    private NotificacaoService notificacoes;

    private final Profissional bia = profissional(PROFISSIONAL_ID, EMPRESA_ID, "Bia Lima", BIA.id());
    private final Servico corte = servico(SERVICO_ID, EMPRESA_ID, "Corte", 30, "40.00");
    private final Cliente joana = cliente(JOANA_ID, EMPRESA_ID, "Joana Dias", "11987654321", "joana@email.com", JOANA.id());

    @BeforeEach
    void configurar() {
        lenient().when(profissionais.travarParaAgendar(PROFISSIONAL_ID, EMPRESA_ID)).thenReturn(Optional.of(bia));
        lenient().when(disponibilidade.exigirServicoDoProfissional(EMPRESA_ID, bia, SERVICO_ID)).thenReturn(corte);
        lenient().when(clientes.findByIdAndEmpresaId(JOANA_ID, EMPRESA_ID)).thenReturn(Optional.of(joana));
        lenient().when(clientes.findByUsuarioIdAndEmpresaId(JOANA.id(), EMPRESA_ID)).thenReturn(Optional.of(joana));
        lenient().when(profissionais.findByEmpresaIdAndIdIn(eq(EMPRESA_ID), any())).thenReturn(List.of(bia));
        lenient().when(clientes.findByEmpresaIdAndIdIn(eq(EMPRESA_ID), any())).thenReturn(List.of(joana));
        lenient().when(servicos.findByEmpresaIdAndIdIn(eq(EMPRESA_ID), any())).thenReturn(List.of(corte));
        lenient().when(agendamentos.saveAndFlush(any(Agendamento.class))).thenAnswer(chamada -> chamada.getArgument(0));
    }

    // ---------- agendar ----------

    @Test
    void deveAgendarCopiandoFimEPrecoDoServico() {
        AgendamentoResponse resposta = aAntecedencia(24, 0).agendar(RECEPCAO, pedido(JOANA_ID));

        assertThat(resposta.inicio()).isEqualTo(INICIO);
        assertThat(resposta.fim()).isEqualTo(INICIO.plus(MEIA_HORA));
        assertThat(resposta.preco()).isEqualByComparingTo("40.00");
        assertThat(resposta.status()).isEqualTo(StatusDoAgendamento.AGENDADO);
        assertThat(resposta.profissionalNome()).isEqualTo("Bia Lima");
        assertThat(resposta.clienteNome()).isEqualTo("Joana Dias");
        verify(disponibilidade).exigirLivre(bia, INICIO, MEIA_HORA, null);
    }

    @Test
    void deveExigirOClienteQuandoQuemMarcaEAEquipe() {
        assertThatThrownBy(() -> aAntecedencia(24, 0).agendar(ADMIN, pedido(null)))
                .isInstanceOf(ParametroInvalidoException.class);
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    void deveMarcarOClienteLogadoParaSiSemPrecisarDizerQuemE() {
        assertThat(aAntecedencia(24, 0).agendar(JOANA, pedido(null)).clienteId()).isEqualTo(JOANA_ID);
    }

    @Test
    void naoDeveDeixarOClienteMarcarPorOutro() {
        assertThatThrownBy(() -> aAntecedencia(24, 0).agendar(JOANA, pedido(OUTRO_CLIENTE_ID)))
                .isInstanceOf(ParametroInvalidoException.class);
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    void naoDeveAgendarParaClienteDesativado() {
        joana.definirAtivo(false);

        assertThatThrownBy(() -> aAntecedencia(24, 0).agendar(RECEPCAO, pedido(JOANA_ID)))
                .isInstanceOf(ParametroInvalidoException.class);
        assertThatThrownBy(() -> aAntecedencia(24, 0).agendar(JOANA, pedido(null)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void naoDeveDeixarOProfissionalMarcarNaAgendaDoColega() {
        when(acesso.exigirEscritaNaAgenda(BIA, PROFISSIONAL_ID)).thenThrow(new AccessDeniedException("não"));

        assertThatThrownBy(() -> aAntecedencia(24, 0).agendar(BIA, pedido(JOANA_ID)))
                .isInstanceOf(AccessDeniedException.class);
        verify(agendamentos, never()).saveAndFlush(any());
    }

    @Test
    void deveTraduzirADisputaPerdidaNoBancoParaHorarioOcupado() {
        when(agendamentos.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("viola ex_agendamento_sem_sobreposicao"))
                .thenThrow(new CannotAcquireLockException("deadlock detected"));

        exigirConflito("HORARIO_OCUPADO", () -> aAntecedencia(24, 0).agendar(RECEPCAO, pedido(JOANA_ID)));
        exigirConflito("HORARIO_OCUPADO", () -> aAntecedencia(24, 0).agendar(RECEPCAO, pedido(JOANA_ID)));
    }

    @Test
    void naoDeveEsconderOutraViolacaoDoBanco() {
        when(agendamentos.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("viola outra coisa"));

        assertThatThrownBy(() -> aAntecedencia(24, 0).agendar(RECEPCAO, pedido(JOANA_ID)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---------- ver ----------

    @Test
    void deveMostrarAoProfissionalONomeDoClienteMasNaoOId() {
        existente();

        AgendamentoResponse resposta = aAntecedencia(24, 0).buscar(BIA, AGENDAMENTO_ID);

        assertThat(resposta.clienteNome()).isEqualTo("Joana Dias");
        assertThat(resposta.clienteId()).isNull();
        verify(acesso).exigirLeituraDaAgenda(BIA, PROFISSIONAL_ID);
    }

    @Test
    void deveDarNaoEncontradoAoClienteQueProcuraOAgendamentoDeOutro() {
        Agendamento deOutro = novo(OUTRO_CLIENTE_ID);
        when(agendamentos.findByIdAndEmpresaId(AGENDAMENTO_ID, EMPRESA_ID)).thenReturn(Optional.of(deOutro));

        assertThatThrownBy(() -> aAntecedencia(24, 0).buscar(JOANA, AGENDAMENTO_ID))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("AGENDAMENTO_NAO_ENCONTRADO");
    }

    @Test
    void deveListarOsDiasInteirosNoFusoDaEmpresaSoComOsDoClienteLogado() {
        when(disponibilidade.fusoDaEmpresa(EMPRESA_ID)).thenReturn(ZoneId.of("America/Sao_Paulo"));
        when(agendamentos.listar(eq(EMPRESA_ID), eq(Instant.parse("2027-01-04T03:00:00Z")),
                eq(Instant.parse("2027-01-06T03:00:00Z")), eq(null), eq(JOANA_ID), any()))
                .thenReturn(new PageImpl<>(List.of(novo(JOANA_ID))));

        assertThat(aAntecedencia(24, 0)
                .listar(JOANA, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 5), null, 0, 50).conteudo()).hasSize(1);
    }

    @Test
    void deveRestringirAListaDoProfissionalAPropriaAgenda() {
        when(disponibilidade.fusoDaEmpresa(EMPRESA_ID)).thenReturn(ZoneOffset.UTC);
        when(profissionais.findByUsuarioIdAndEmpresaId(BIA.id(), EMPRESA_ID)).thenReturn(Optional.of(bia));
        when(agendamentos.listar(eq(EMPRESA_ID), any(), any(), eq(PROFISSIONAL_ID), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of()));
        LocalDate dia = LocalDate.of(2027, 1, 4);

        assertThat(aAntecedencia(24, 0).listar(BIA, dia, dia, null, 0, 50).conteudo()).isEmpty();
    }

    @Test
    void deveRecusarPeriodoInvertido() {
        assertThatThrownBy(() -> aAntecedencia(24, 0)
                .listar(ADMIN, LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 4), null, 0, 50))
                .isInstanceOf(ParametroInvalidoException.class);
    }

    // ---------- cancelar ----------

    @Test
    void deveDeixarOClienteCancelarComExatasDuasHorasMasNaoComMenos() {
        Agendamento marcado = existente();

        exigirConflito("ANTECEDENCIA_MINIMA", () -> aAntecedencia(1, 59).cancelar(JOANA, AGENDAMENTO_ID));
        assertThat(marcado.getStatus()).isEqualTo(StatusDoAgendamento.AGENDADO);

        aAntecedencia(2, 0).cancelar(JOANA, AGENDAMENTO_ID);
        assertThat(marcado.getStatus()).isEqualTo(StatusDoAgendamento.CANCELADO);
    }

    @Test
    void deveDeixarAEquipeCancelarEmCimaDaHora() {
        for (UsuarioLogado quem : List.of(ADMIN, RECEPCAO, BIA)) {
            existente();
            assertThat(aAntecedencia(0, 1).cancelar(quem, AGENDAMENTO_ID).status())
                    .isEqualTo(StatusDoAgendamento.CANCELADO);
        }
    }

    @Test
    void naoDeveMexerNoQueJaFoiEncerrado() {
        existente().mudarStatus(StatusDoAgendamento.CANCELADO);
        AgendamentoService service = aAntecedencia(24, 0);

        exigirConflito("AGENDAMENTO_ENCERRADO", () -> service.cancelar(ADMIN, AGENDAMENTO_ID));
        exigirConflito("AGENDAMENTO_ENCERRADO", () -> service.remarcar(ADMIN, AGENDAMENTO_ID, para(INICIO)));
        exigirConflito("AGENDAMENTO_ENCERRADO", () -> service.concluir(ADMIN, AGENDAMENTO_ID));
        exigirConflito("AGENDAMENTO_ENCERRADO", () -> service.marcarFalta(ADMIN, AGENDAMENTO_ID));
    }

    // ---------- remarcar ----------

    @Test
    void deveRemarcarMantendoDuracaoEPrecoDeQuandoFoiMarcado() {
        existente();
        corte.atualizar("Corte", 60, new BigDecimal("90.00"));
        Instant novoInicio = INICIO.plus(Duration.ofMinutes(15));

        AgendamentoResponse resposta = aAntecedencia(24, 0).remarcar(JOANA, AGENDAMENTO_ID, para(novoInicio));

        assertThat(resposta.inicio()).isEqualTo(novoInicio);
        assertThat(resposta.fim()).isEqualTo(novoInicio.plus(MEIA_HORA));
        assertThat(resposta.preco()).isEqualByComparingTo("40.00");
        verify(disponibilidade).exigirLivre(bia, novoInicio, MEIA_HORA, AGENDAMENTO_ID);
    }

    @Test
    void deveContarAAntecedenciaDeRemarcarPeloHorarioAntigo() {
        existente();

        exigirConflito("ANTECEDENCIA_MINIMA", () -> aAntecedencia(1, 59)
                .remarcar(JOANA, AGENDAMENTO_ID, para(INICIO.plus(Duration.ofDays(7)))));
    }

    @Test
    void naoDeveRemarcarParaUmHorarioOcupado() {
        Agendamento marcado = existente();
        Instant ocupado = INICIO.plus(Duration.ofHours(1));
        doThrow(ConflitoException.horarioOcupado()).when(disponibilidade)
                .exigirLivre(bia, ocupado, MEIA_HORA, AGENDAMENTO_ID);

        exigirConflito("HORARIO_OCUPADO", () -> aAntecedencia(24, 0).remarcar(ADMIN, AGENDAMENTO_ID, para(ocupado)));
        assertThat(marcado.getInicio()).isEqualTo(INICIO);
    }

    // ---------- concluir e faltou ----------

    @Test
    void deveEncerrarSoDepoisDeOAtendimentoComecar() {
        existente();
        exigirConflito("AGENDAMENTO_NAO_INICIADO", () -> aAntecedencia(0, 1).concluir(BIA, AGENDAMENTO_ID));
        exigirConflito("AGENDAMENTO_NAO_INICIADO", () -> aAntecedencia(0, 1).marcarFalta(BIA, AGENDAMENTO_ID));

        assertThat(aAntecedencia(0, 0).concluir(BIA, AGENDAMENTO_ID).status()).isEqualTo(StatusDoAgendamento.CONCLUIDO);
        existente();
        assertThat(aAntecedencia(0, 0).marcarFalta(RECEPCAO, AGENDAMENTO_ID).status())
                .isEqualTo(StatusDoAgendamento.FALTOU);
    }

    // ---------- apoio ----------

    /** O serviço com o relógio parado a tantas horas e minutos do INICIO. */
    private AgendamentoService aAntecedencia(int horas, int minutos) {
        Instant agora = INICIO.minus(Duration.ofMinutes(horas * 60L + minutos));
        return new AgendamentoService(agendamentos, profissionais, clientes, servicos, acesso, disponibilidade,
                espera, notificacoes,
                new AgendamentoProperties(Duration.ofHours(2)), Clock.fixed(agora, ZoneOffset.UTC),
                mock(AuditoriaService.class));
    }

    private Agendamento existente() {
        Agendamento marcado = novo(JOANA_ID);
        lenient().when(agendamentos.travar(AGENDAMENTO_ID, EMPRESA_ID)).thenReturn(Optional.of(marcado));
        lenient().when(agendamentos.findByIdAndEmpresaId(AGENDAMENTO_ID, EMPRESA_ID)).thenReturn(Optional.of(marcado));
        return marcado;
    }

    private static Agendamento novo(Long clienteId) {
        Agendamento agendamento = new Agendamento(EMPRESA_ID, PROFISSIONAL_ID, clienteId, SERVICO_ID, INICIO,
                INICIO.plus(MEIA_HORA), new BigDecimal("40.00"), Instant.EPOCH);
        ReflectionTestUtils.setField(agendamento, "id", AGENDAMENTO_ID);
        return agendamento;
    }

    private static AgendamentoRequest pedido(Long clienteId) {
        return new AgendamentoRequest(
                PROFISSIONAL_ID, SERVICO_ID, clienteId, OffsetDateTime.parse("2027-01-04T09:00:00-03:00"));
    }

    private static RemarcacaoRequest para(Instant inicio) {
        return new RemarcacaoRequest(inicio.atOffset(ZoneOffset.UTC));
    }

    private static void exigirConflito(String codigo, ThrowingCallable acao) {
        assertThatThrownBy(acao)
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo())
                .isEqualTo(codigo);
    }
}
