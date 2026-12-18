package com.matheus.agendapro.agenda.service;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agenda.dto.HorarioRequest;
import com.matheus.agendapro.agenda.dto.HorarioResponse;
import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;
import com.matheus.agendapro.agenda.repository.HorarioDeTrabalhoRepository;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.Restricoes;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

@Service
public class HorarioService {

    private static final String RESTRICAO_SOBREPOSICAO = "ex_horario_sem_sobreposicao";

    private final HorarioDeTrabalhoRepository horarios;
    private final AcessoAoProfissional acesso;

    public HorarioService(HorarioDeTrabalhoRepository horarios, AcessoAoProfissional acesso) {
        this.horarios = horarios;
        this.acesso = acesso;
    }

    /** Qualquer usuário logado vê os horários (o cliente precisa deles para agendar). */
    @Transactional(readOnly = true)
    public PaginaResponse<HorarioResponse> listar(Long empresaId, Long profissionalId, int pagina, int tamanho) {
        acesso.buscar(empresaId, profissionalId);
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("diaDaSemana", "horaInicio", "id"));
        Page<HorarioDeTrabalho> resultado =
                horarios.findByEmpresaIdAndProfissionalId(empresaId, profissionalId, pedido);
        return PaginaResponse.de(resultado.map(HorarioResponse::de));
    }

    @Transactional
    public HorarioResponse cadastrar(UsuarioLogado logado, Long profissionalId, HorarioRequest request) {
        acesso.exigirEscritaNaAgenda(logado, profissionalId);

        // o banco guarda minutos cheios: segundos e frações seriam descartados de qualquer jeito
        LocalTime inicio = request.horaInicio().truncatedTo(ChronoUnit.MINUTES);
        LocalTime fim = request.horaFim().truncatedTo(ChronoUnit.MINUTES);
        if (!inicio.isBefore(fim)) {
            throw new ParametroInvalidoException("A hora de início deve ser anterior à hora de fim.");
        }

        short dia = request.diaDaSemana().shortValue();
        Long empresaId = logado.empresaId();
        if (horarios.existsByEmpresaIdAndProfissionalIdAndDiaDaSemanaAndHoraInicioLessThanAndHoraFimGreaterThan(
                empresaId, profissionalId, dia, fim, inicio)) {
            throw ConflitoException.horarioSobreposto();
        }

        try {
            HorarioDeTrabalho novo = new HorarioDeTrabalho(empresaId, profissionalId, dia, inicio, fim);
            return HorarioResponse.de(horarios.saveAndFlush(novo));
        } catch (DataIntegrityViolationException e) {
            // duas requisições ao mesmo tempo passam pela checagem acima; a exclusão do banco desempata
            if (Restricoes.violou(e, RESTRICAO_SOBREPOSICAO)) {
                throw ConflitoException.horarioSobreposto();
            }
            throw e;
        }
    }

    @Transactional
    public void remover(UsuarioLogado logado, Long profissionalId, Long horarioId) {
        acesso.exigirEscritaNaAgenda(logado, profissionalId);
        HorarioDeTrabalho horario = horarios
                .findByIdAndProfissionalIdAndEmpresaId(horarioId, profissionalId, logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::horario);
        horarios.delete(horario);
    }
}
