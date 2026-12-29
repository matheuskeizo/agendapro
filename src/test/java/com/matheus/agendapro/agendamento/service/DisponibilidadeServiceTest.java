package com.matheus.agendapro.agendamento.service;

import static com.matheus.agendapro.ModelosDeTeste.empresa;
import static com.matheus.agendapro.ModelosDeTeste.profissional;
import static com.matheus.agendapro.ModelosDeTeste.servico;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.matheus.agendapro.agenda.model.Bloqueio;
import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;
import com.matheus.agendapro.agenda.repository.BloqueioRepository;
import com.matheus.agendapro.agenda.repository.HorarioDeTrabalhoRepository;
import com.matheus.agendapro.agendamento.model.Agendamento;
import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;
import com.matheus.agendapro.agendamento.repository.AgendamentoRepository;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.repository.ProfissionalServicoRepository;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

@ExtendWith(MockitoExtension.class)
class DisponibilidadeServiceTest {

    private static final Long EMPRESA_ID = 3L;
    private static final Long PROFISSIONAL_ID = 10L;
    private static final Long SERVICO_ID = 5L;
    private static final LocalDate SEGUNDA = LocalDate.of(2027, 1, 4);
    private static final Duration MEIA_HORA = Duration.ofMinutes(30);

    @Mock
    private EmpresaRepository empresas;
    @Mock
    private HorarioDeTrabalhoRepository horarios;
    @Mock
    private BloqueioRepository bloqueios;
    @Mock
    private AgendamentoRepository agendamentos;
    @Mock
    private ServicoRepository servicos;
    @Mock
    private ProfissionalServicoRepository vinculos;
    @Mock
    private AcessoAoProfissional acesso;

    private final Profissional bia = profissional(PROFISSIONAL_ID, EMPRESA_ID, "Bia Lima", null);
    private final Servico corte = servico(SERVICO_ID, EMPRESA_ID, "Corte", 30, "40");

    /** Expediente de segunda, das 9h às 11h, com nada marcado. Cada teste muda só o que interessa. */
    @BeforeEach
    void configurar() {
        lenient().when(empresas.findById(EMPRESA_ID)).thenReturn(Optional.of(empresa(EMPRESA_ID, "studio-aurora")));
        lenient().when(acesso.buscar(EMPRESA_ID, PROFISSIONAL_ID)).thenReturn(bia);
        lenient().when(servicos.findByIdAndEmpresaId(SERVICO_ID, EMPRESA_ID)).thenReturn(Optional.of(corte));
        lenient().when(vinculos.existsByEmpresaIdAndProfissionalIdAndServicoId(EMPRESA_ID, PROFISSIONAL_ID, SERVICO_ID))
                .thenReturn(true);
        lenient().when(horarios.findByEmpresaIdAndProfissionalIdAndDiaDaSemanaOrderByHoraInicio(
                        EMPRESA_ID, PROFISSIONAL_ID, (short) 1))
                .thenReturn(List.of(new HorarioDeTrabalho(
                        EMPRESA_ID, PROFISSIONAL_ID, 1, LocalTime.of(9, 0), LocalTime.of(11, 0))));
    }

    // ---------- horários livres ----------

    @Test
    void deveListarAGradeInteiraQuandoNadaEstaMarcado() {
        assertThat(livresAs("08:00")).containsExactly("09:00", "09:15", "09:30", "09:45", "10:00", "10:15", "10:30");
    }

    @Test
    void naoDeveOferecerOQueJaPassouNemOQueComecaAgora() {
        assertThat(livresAs("10:00")).containsExactly("10:15", "10:30");
    }

    @Test
    void naoDeveOferecerOQueCruzaUmBloqueioMasOferecerOQueEncosta() {
        comBloqueio("09:30", "10:00");

        assertThat(livresAs("08:00")).containsExactly("09:00", "10:00", "10:15", "10:30");
    }

    @Test
    void naoDeveOferecerOQueCruzaUmAgendamentoMasOferecerOQueEncosta() {
        comAgendamento(7L, "09:30", "10:00");

        assertThat(livresAs("08:00")).containsExactly("09:00", "10:00", "10:15", "10:30");
    }

    @Test
    void deveRecusarServicoQueOProfissionalNaoExecuta() {
        when(vinculos.existsByEmpresaIdAndProfissionalIdAndServicoId(EMPRESA_ID, PROFISSIONAL_ID, SERVICO_ID))
                .thenReturn(false);

        assertThatThrownBy(() -> livresAs("08:00")).isInstanceOf(ParametroInvalidoException.class);
    }

    @Test
    void deveRecusarServicoInativo() {
        corte.definirAtivo(false);

        assertThatThrownBy(() -> livresAs("08:00")).isInstanceOf(ParametroInvalidoException.class);
    }

    @Test
    void deveRecusarProfissionalInativo() {
        bia.definirAtivo(false);

        assertThatThrownBy(() -> livresAs("08:00")).isInstanceOf(ParametroInvalidoException.class);
    }

    @Test
    void deveDarNaoEncontradoQuandoOServicoNaoEDaEmpresa() {
        when(servicos.findByIdAndEmpresaId(SERVICO_ID, EMPRESA_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> livresAs("08:00")).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---------- conferência de um horário só ----------

    @Test
    void deveAceitarUmInicioDaGradeQueEstaLivre() {
        assertThatCode(() -> as("08:00").exigirLivre(bia, hora("09:15"), MEIA_HORA, null)).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarOPassadoOForaDoExpedienteEOForaDaGrade() {
        assertThatThrownBy(() -> as("10:00").exigirLivre(bia, hora("09:00"), MEIA_HORA, null))
                .isInstanceOf(ParametroInvalidoException.class).hasMessageContaining("já passou");
        for (String foraDaGrade : List.of("08:45", "09:07", "10:45", "11:00")) {
            assertThatThrownBy(() -> as("08:00").exigirLivre(bia, hora(foraDaGrade), MEIA_HORA, null))
                    .isInstanceOf(ParametroInvalidoException.class).hasMessageContaining("expediente");
        }
    }

    @Test
    void deveDarConflitoQuandoOHorarioEstaBloqueadoOuOcupado() {
        comBloqueio("09:00", "09:30");
        assertThatThrownBy(() -> as("08:00").exigirLivre(bia, hora("09:15"), MEIA_HORA, null))
                .isInstanceOf(ConflitoException.class)
                .extracting(e -> ((ConflitoException) e).getCodigo()).isEqualTo("HORARIO_OCUPADO");

        when(bloqueios.findByEmpresaIdAndProfissionalIdAndInicioLessThanAndFimGreaterThan(any(), any(), any(), any()))
                .thenReturn(List.of());
        comAgendamento(7L, "09:00", "09:30");
        assertThatThrownBy(() -> as("08:00").exigirLivre(bia, hora("09:15"), MEIA_HORA, null))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    void deveIgnorarOProprioAgendamentoAoRemarcarMasNaoOsOutros() {
        comAgendamento(7L, "09:00", "09:30");

        assertThatCode(() -> as("08:00").exigirLivre(bia, hora("09:15"), MEIA_HORA, 7L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> as("08:00").exigirLivre(bia, hora("09:15"), MEIA_HORA, 8L))
                .isInstanceOf(ConflitoException.class);
    }

    // ---------- apoio ----------

    private DisponibilidadeService as(String horaLocal) {
        return new DisponibilidadeService(empresas, horarios, bloqueios, agendamentos, servicos, vinculos, acesso,
                Clock.fixed(hora(horaLocal), ZoneOffset.UTC));
    }

    private List<String> livresAs(String horaLocal) {
        return as(horaLocal).livres(EMPRESA_ID, PROFISSIONAL_ID, SERVICO_ID, SEGUNDA).inicios().stream()
                .map(inicio -> inicio.atZone(ZoneId.of("America/Sao_Paulo")).toLocalTime().toString())
                .toList();
    }

    private void comBloqueio(String inicio, String fim) {
        when(bloqueios.findByEmpresaIdAndProfissionalIdAndInicioLessThanAndFimGreaterThan(
                eq(EMPRESA_ID), eq(PROFISSIONAL_ID), any(), any()))
                .thenReturn(List.of(new Bloqueio(
                        EMPRESA_ID, PROFISSIONAL_ID, hora(inicio), hora(fim), null, Instant.EPOCH)));
    }

    private void comAgendamento(Long id, String inicio, String fim) {
        Agendamento marcado = new Agendamento(EMPRESA_ID, PROFISSIONAL_ID, 1L, SERVICO_ID, hora(inicio), hora(fim),
                BigDecimal.TEN, Instant.EPOCH);
        ReflectionTestUtils.setField(marcado, "id", id);
        when(agendamentos.findByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
                eq(EMPRESA_ID), eq(PROFISSIONAL_ID), eq(StatusDoAgendamento.CANCELADO), any(), any()))
                .thenReturn(List.of(marcado));
    }

    private static Instant hora(String horaLocal) {
        return OffsetDateTime.parse("2027-01-04T" + horaLocal + ":00-03:00").toInstant();
    }
}
