package com.matheus.agendapro.agenda.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyShort;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.ModelosDeTeste;
import com.matheus.agendapro.agenda.dto.HorarioRequest;
import com.matheus.agendapro.agenda.dto.HorarioResponse;
import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;
import com.matheus.agendapro.agenda.repository.HorarioDeTrabalhoRepository;
import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class HorarioServiceTest {

    private static final Long EMPRESA_ID = 3L;
    private static final Long PROFISSIONAL_ID = 10L;
    private static final UsuarioLogado ADMIN = new UsuarioLogado(1L, EMPRESA_ID, Papel.ADMIN);

    @Mock
    private HorarioDeTrabalhoRepository horarios;

    @Mock
    private AcessoAoProfissional acesso;

    private HorarioService service;

    @BeforeEach
    void configurar() {
        service = new HorarioService(horarios, acesso, mock(AuditoriaService.class));
        lenient().when(acesso.exigirEscritaNaAgenda(any(), eq(PROFISSIONAL_ID)))
                .thenReturn(ModelosDeTeste.profissional(PROFISSIONAL_ID, EMPRESA_ID, "Bia Lima", null));
    }

    // ---------- listar ----------

    @Test
    void deveListarOsHorariosDoProfissionalOrdenadosPorDiaEHora() {
        when(horarios.findByEmpresaIdAndProfissionalId(eq(EMPRESA_ID), eq(PROFISSIONAL_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(horario(5L, 1, "09:00", "12:00"))));

        PaginaResponse<HorarioResponse> pagina = service.listar(EMPRESA_ID, PROFISSIONAL_ID, 0, 50);

        ArgumentCaptor<Pageable> pedido = ArgumentCaptor.forClass(Pageable.class);
        verify(horarios).findByEmpresaIdAndProfissionalId(eq(EMPRESA_ID), eq(PROFISSIONAL_ID), pedido.capture());
        assertThat(pedido.getValue().getSort().toString()).isEqualTo("diaDaSemana: ASC,horaInicio: ASC,id: ASC");
        verify(acesso).buscar(EMPRESA_ID, PROFISSIONAL_ID);
        assertThat(pagina.conteudo()).hasSize(1);
        assertThat(pagina.conteudo().get(0).diaDaSemana()).isEqualTo(1);
        assertThat(pagina.conteudo().get(0).horaInicio()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void naoDeveListarHorariosDeProfissionalDeOutraEmpresa() {
        when(acesso.buscar(EMPRESA_ID, PROFISSIONAL_ID)).thenThrow(RecursoNaoEncontradoException.profissional());

        assertThatThrownBy(() -> service.listar(EMPRESA_ID, PROFISSIONAL_ID, 0, 50))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(horarios, never()).findByEmpresaIdAndProfissionalId(any(), any(), any());
    }

    // ---------- cadastrar ----------

    @Test
    void deveCadastrarOHorarioNaEmpresaDoToken() {
        simularGravacaoComId(5L);

        HorarioResponse resposta = service.cadastrar(ADMIN, PROFISSIONAL_ID, request(1, "09:00", "12:00"));

        ArgumentCaptor<HorarioDeTrabalho> salvo = ArgumentCaptor.forClass(HorarioDeTrabalho.class);
        verify(horarios).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getEmpresaId()).isEqualTo(EMPRESA_ID);
        assertThat(salvo.getValue().getProfissionalId()).isEqualTo(PROFISSIONAL_ID);
        assertThat(salvo.getValue().getDiaDaSemana()).isEqualTo((short) 1);
        assertThat(salvo.getValue().getHoraInicio()).isEqualTo(LocalTime.of(9, 0));
        assertThat(salvo.getValue().getHoraFim()).isEqualTo(LocalTime.of(12, 0));
        assertThat(resposta.id()).isEqualTo(5L);
        verify(acesso).exigirEscritaNaAgenda(ADMIN, PROFISSIONAL_ID);
    }

    @Test
    void deveCortarSegundosEFracoesDasHoras() {
        simularGravacaoComId(5L);

        service.cadastrar(ADMIN, PROFISSIONAL_ID, new HorarioRequest(2, LocalTime.of(9, 0, 45, 123), LocalTime.of(12, 30, 59)));

        ArgumentCaptor<HorarioDeTrabalho> salvo = ArgumentCaptor.forClass(HorarioDeTrabalho.class);
        verify(horarios).saveAndFlush(salvo.capture());
        assertThat(salvo.getValue().getHoraInicio()).isEqualTo(LocalTime.of(9, 0));
        assertThat(salvo.getValue().getHoraFim()).isEqualTo(LocalTime.of(12, 30));
    }

    @Test
    void deveRecusarHoraDeInicioIgualOuPosteriorAoFim() {
        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, request(1, "12:00", "12:00")))
                .isInstanceOf(ParametroInvalidoException.class);
        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, request(1, "13:00", "09:00")))
                .isInstanceOf(ParametroInvalidoException.class);
        // 09:00:10 a 09:00:50 vira 09:00 a 09:00 depois de cortar os segundos
        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID,
                new HorarioRequest(1, LocalTime.of(9, 0, 10), LocalTime.of(9, 0, 50))))
                .isInstanceOf(ParametroInvalidoException.class);

        verify(horarios, never()).saveAndFlush(any());
    }

    @Test
    void deveRecusarHorarioQueSobrepoeOutroDoMesmoDia() {
        when(horarios.existsByEmpresaIdAndProfissionalIdAndDiaDaSemanaAndHoraInicioLessThanAndHoraFimGreaterThan(
                EMPRESA_ID, PROFISSIONAL_ID, (short) 1, LocalTime.of(13, 0), LocalTime.of(11, 0))).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, request(1, "11:00", "13:00")))
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo())
                .isEqualTo("HORARIO_SOBREPOSTO");

        verify(horarios, never()).saveAndFlush(any());
    }

    @Test
    void deveChecarASobreposicaoNoDiaCertoComOFimNoLugarCerto() {
        simularGravacaoComId(5L);

        service.cadastrar(ADMIN, PROFISSIONAL_ID, request(4, "14:00", "18:00"));

        // um intervalo existente [i, f) se sobrepõe a [14:00, 18:00) quando i < 18:00 e f > 14:00
        verify(horarios).existsByEmpresaIdAndProfissionalIdAndDiaDaSemanaAndHoraInicioLessThanAndHoraFimGreaterThan(
                EMPRESA_ID, PROFISSIONAL_ID, (short) 4, LocalTime.of(18, 0), LocalTime.of(14, 0));
    }

    @Test
    void deveTraduzirACorridaDaExclusaoDoBancoParaConflito() {
        when(horarios.saveAndFlush(any(HorarioDeTrabalho.class))).thenThrow(new DataIntegrityViolationException(
                "conflicting key value violates exclusion constraint \"ex_horario_sem_sobreposicao\""));

        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, request(1, "09:00", "12:00")))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void naoDeveEngolirOutraViolacaoDeIntegridade() {
        when(horarios.saveAndFlush(any(HorarioDeTrabalho.class)))
                .thenThrow(new DataIntegrityViolationException("violates check constraint \"ck_horario_dia\""));

        assertThatThrownBy(() -> service.cadastrar(ADMIN, PROFISSIONAL_ID, request(1, "09:00", "12:00")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void naoDeveCadastrarQuandoOAcessoENegado() {
        UsuarioLogado colega = new UsuarioLogado(22L, EMPRESA_ID, Papel.PROFISSIONAL);
        when(acesso.exigirEscritaNaAgenda(colega, PROFISSIONAL_ID)).thenThrow(new AccessDeniedException("não é sua agenda"));

        assertThatThrownBy(() -> service.cadastrar(colega, PROFISSIONAL_ID, request(1, "09:00", "12:00")))
                .isInstanceOf(AccessDeniedException.class);

        verify(horarios, never()).saveAndFlush(any());
        verify(horarios, never())
                .existsByEmpresaIdAndProfissionalIdAndDiaDaSemanaAndHoraInicioLessThanAndHoraFimGreaterThan(
                        anyLong(), anyLong(), anyShort(), any(), any());
    }

    // ---------- remover ----------

    @Test
    void deveRemoverOHorarioDoProprioProfissionalNaEmpresaDoToken() {
        HorarioDeTrabalho horario = horario(5L, 1, "09:00", "12:00");
        when(horarios.findByIdAndProfissionalIdAndEmpresaId(5L, PROFISSIONAL_ID, EMPRESA_ID))
                .thenReturn(Optional.of(horario));

        service.remover(ADMIN, PROFISSIONAL_ID, 5L);

        verify(acesso).exigirEscritaNaAgenda(ADMIN, PROFISSIONAL_ID);
        verify(horarios).delete(horario);
    }

    @Test
    void deveDarNaoEncontradoQuandoOHorarioNaoEDesteProfissionalNemDestaEmpresa() {
        when(horarios.findByIdAndProfissionalIdAndEmpresaId(5L, PROFISSIONAL_ID, EMPRESA_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.remover(ADMIN, PROFISSIONAL_ID, 5L))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .extracting(e -> ((RecursoNaoEncontradoException) e).getCodigo())
                .isEqualTo("HORARIO_NAO_ENCONTRADO");

        verify(horarios, never()).delete(any());
    }

    @Test
    void naoDeveRemoverQuandoOAcessoENegado() {
        UsuarioLogado colega = new UsuarioLogado(22L, EMPRESA_ID, Papel.PROFISSIONAL);
        when(acesso.exigirEscritaNaAgenda(colega, PROFISSIONAL_ID)).thenThrow(new AccessDeniedException("não é sua agenda"));

        assertThatThrownBy(() -> service.remover(colega, PROFISSIONAL_ID, 5L))
                .isInstanceOf(AccessDeniedException.class);

        verify(horarios, never()).delete(any());
        verify(horarios, never()).findByIdAndProfissionalIdAndEmpresaId(any(), any(), any());
    }

    // ---------- apoio ----------

    private void simularGravacaoComId(Long id) {
        when(horarios.saveAndFlush(any(HorarioDeTrabalho.class))).thenAnswer(chamada -> {
            HorarioDeTrabalho horario = chamada.getArgument(0);
            ReflectionTestUtils.setField(horario, "id", id);
            return horario;
        });
    }

    private static HorarioDeTrabalho horario(Long id, int dia, String inicio, String fim) {
        HorarioDeTrabalho horario = new HorarioDeTrabalho(
                EMPRESA_ID, PROFISSIONAL_ID, dia, LocalTime.parse(inicio), LocalTime.parse(fim));
        ReflectionTestUtils.setField(horario, "id", id);
        return horario;
    }

    private static HorarioRequest request(int dia, String inicio, String fim) {
        return new HorarioRequest(dia, LocalTime.parse(inicio), LocalTime.parse(fim));
    }
}
