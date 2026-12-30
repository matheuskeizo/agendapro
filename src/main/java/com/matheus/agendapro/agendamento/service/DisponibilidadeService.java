package com.matheus.agendapro.agendamento.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agenda.repository.BloqueioRepository;
import com.matheus.agendapro.agenda.repository.HorarioDeTrabalhoRepository;
import com.matheus.agendapro.agendamento.dto.HorariosLivresResponse;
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

/**
 * Responde "o que está livre?" e "este horário está livre?" com a mesma conta, para a lista nunca oferecer
 * algo que o agendamento recuse. É a primeira camada contra conflito; a segunda é a exclusão no banco.
 */
@Service
public class DisponibilidadeService {

    private final EmpresaRepository empresas;
    private final HorarioDeTrabalhoRepository horarios;
    private final BloqueioRepository bloqueios;
    private final AgendamentoRepository agendamentos;
    private final ServicoRepository servicos;
    private final ProfissionalServicoRepository vinculos;
    private final AcessoAoProfissional acesso;
    private final Clock relogio;

    public DisponibilidadeService(
            EmpresaRepository empresas,
            HorarioDeTrabalhoRepository horarios,
            BloqueioRepository bloqueios,
            AgendamentoRepository agendamentos,
            ServicoRepository servicos,
            ProfissionalServicoRepository vinculos,
            AcessoAoProfissional acesso,
            Clock relogio) {
        this.empresas = empresas;
        this.horarios = horarios;
        this.bloqueios = bloqueios;
        this.agendamentos = agendamentos;
        this.servicos = servicos;
        this.vinculos = vinculos;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public HorariosLivresResponse livres(Long empresaId, Long profissionalId, Long servicoId, LocalDate dia) {
        Profissional profissional = acesso.buscar(empresaId, profissionalId);
        exigirAtivo(profissional);
        Duration duracao = Duration.ofMinutes(
                exigirServicoDoProfissional(empresaId, profissional, servicoId).getDuracaoMinutos());

        return new HorariosLivresResponse(profissionalId, servicoId, dia, livres(profissional, dia, duracao));
    }

    /** Como livres(), mas sem recusar: cadastro desativado ou desvinculado é só "nenhuma vaga". */
    List<Instant> vagas(Profissional profissional, Servico servico, LocalDate dia) {
        boolean atende = profissional.isAtivo() && servico.isAtivo()
                && vinculos.existsByEmpresaIdAndProfissionalIdAndServicoId(
                        profissional.getEmpresaId(), profissional.getId(), servico.getId());
        return atende ? livres(profissional, dia, Duration.ofMinutes(servico.getDuracaoMinutos())) : List.of();
    }

    /** O serviço cabe no expediente do dia, mesmo que não haja horário livre agora. */
    void exigirExpediente(Profissional profissional, Servico servico, LocalDate dia) {
        exigirAtivo(profissional);
        if (grade(profissional, dia, fusoDaEmpresa(profissional.getEmpresaId()),
                Duration.ofMinutes(servico.getDuracaoMinutos())).isEmpty()) {
            throw new ParametroInvalidoException("O profissional não atende nesse dia. Escolha outro.");
        }
    }

    private List<Instant> livres(Profissional profissional, LocalDate dia, Duration duracao) {
        List<Instant> inicios = grade(profissional, dia, fusoDaEmpresa(profissional.getEmpresaId()), duracao);
        if (inicios.isEmpty()) {
            return inicios;
        }
        // uma consulta para o dia inteiro, em vez de uma por horário
        List<Periodo> ocupados =
                ocupados(profissional, inicios.getFirst(), inicios.getLast().plus(duracao), null);
        Instant agora = relogio.instant();
        return inicios.stream()
                .filter(inicio -> inicio.isAfter(agora))
                .filter(inicio -> ocupados.stream().noneMatch(ocupado -> ocupado.cruza(inicio, inicio.plus(duracao))))
                .toList();
    }

    /** O serviço existe na empresa, está ativo e é executado por este profissional. */
    Servico exigirServicoDoProfissional(Long empresaId, Profissional profissional, Long servicoId) {
        Servico servico = servicos.findByIdAndEmpresaId(servicoId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::servico);
        if (!servico.isAtivo()) {
            throw new ParametroInvalidoException("Esse serviço está desativado.");
        }
        if (!vinculos.existsByEmpresaIdAndProfissionalIdAndServicoId(empresaId, profissional.getId(), servicoId)) {
            throw new ParametroInvalidoException("Esse profissional não executa o serviço informado.");
        }
        return servico;
    }

    /** Vale para todos os papéis. ignorarAgendamentoId serve ao remarcar, que pode cruzar o próprio horário antigo. */
    void exigirLivre(Profissional profissional, Instant inicio, Duration duracao, Long ignorarAgendamentoId) {
        exigirAtivo(profissional);
        if (!inicio.isAfter(relogio.instant())) {
            throw new ParametroInvalidoException("Esse horário já passou.");
        }
        ZoneId fuso = fusoDaEmpresa(profissional.getEmpresaId());
        LocalDate dia = inicio.atZone(fuso).toLocalDate();
        if (!grade(profissional, dia, fuso, duracao).contains(inicio)) {
            throw new ParametroInvalidoException(
                    "Esse início não faz parte do expediente do profissional. Consulte os horários livres.");
        }
        if (!ocupados(profissional, inicio, inicio.plus(duracao), ignorarAgendamentoId).isEmpty()) {
            throw ConflitoException.horarioOcupado();
        }
    }

    ZoneId fusoDaEmpresa(Long empresaId) {
        return ZoneId.of(empresas.findById(empresaId)
                .orElseThrow(RecursoNaoEncontradoException::empresa)
                .getFusoHorario());
    }

    private List<Instant> grade(Profissional profissional, LocalDate dia, ZoneId fuso, Duration duracao) {
        return GradeDeHorarios.inicios(
                dia, fuso,
                horarios.findByEmpresaIdAndProfissionalIdAndDiaDaSemanaOrderByHoraInicio(
                        profissional.getEmpresaId(), profissional.getId(), (short) dia.getDayOfWeek().getValue()),
                duracao);
    }

    /** Bloqueios e agendamentos não cancelados que cruzam [de, ate). */
    private List<Periodo> ocupados(Profissional profissional, Instant de, Instant ate, Long ignorarAgendamentoId) {
        Long empresaId = profissional.getEmpresaId();
        Stream<Periodo> bloqueados = bloqueios
                .findByEmpresaIdAndProfissionalIdAndInicioLessThanAndFimGreaterThan(
                        empresaId, profissional.getId(), ate, de)
                .stream()
                .map(bloqueio -> new Periodo(bloqueio.getInicio(), bloqueio.getFim()));
        Stream<Periodo> agendados = agendamentos
                .findByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
                        empresaId, profissional.getId(), StatusDoAgendamento.CANCELADO, ate, de)
                .stream()
                .filter(agendamento -> !agendamento.getId().equals(ignorarAgendamentoId))
                .map(agendamento -> new Periodo(agendamento.getInicio(), agendamento.getFim()));
        return Stream.concat(bloqueados, agendados).toList();
    }

    private static void exigirAtivo(Profissional profissional) {
        if (!profissional.isAtivo()) {
            throw new ParametroInvalidoException("Esse profissional está desativado.");
        }
    }

    private record Periodo(Instant inicio, Instant fim) {

        boolean cruza(Instant outroInicio, Instant outroFim) {
            return inicio.isBefore(outroFim) && fim.isAfter(outroInicio);
        }
    }
}
