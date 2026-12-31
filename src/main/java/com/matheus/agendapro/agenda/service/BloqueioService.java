package com.matheus.agendapro.agenda.service;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agenda.dto.BloqueioRequest;
import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.model.Bloqueio;
import com.matheus.agendapro.agenda.repository.BloqueioRepository;
import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;
import com.matheus.agendapro.agendamento.repository.AgendamentoRepository;
import com.matheus.agendapro.agendamento.service.EsperaService;
import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

/**
 * Bloqueios podem se sobrepor (duas folgas que se cruzam não fazem mal), mas não podem cobrir um horário
 * já agendado.
 */
@Service
public class BloqueioService {

    private final BloqueioRepository bloqueios;
    private final AgendamentoRepository agendamentos;
    private final ProfissionalRepository profissionais;
    private final AcessoAoProfissional acesso;
    private final Clock relogio;
    private final AuditoriaService auditoria;
    private final EsperaService espera;

    public BloqueioService(
            BloqueioRepository bloqueios,
            AgendamentoRepository agendamentos,
            ProfissionalRepository profissionais,
            AcessoAoProfissional acesso,
            Clock relogio, AuditoriaService auditoria,
            EsperaService espera) {
        this.bloqueios = bloqueios;
        this.agendamentos = agendamentos;
        this.profissionais = profissionais;
        this.acesso = acesso;
        this.relogio = relogio;
        this.auditoria = auditoria;
        this.espera = espera;
    }

    /** de e ate são opcionais, mas andam juntos: com eles, só vêm os bloqueios que cruzam o período. */
    @Transactional(readOnly = true)
    public PaginaResponse<BloqueioResponse> listar(
            UsuarioLogado logado, Long profissionalId, OffsetDateTime de, OffsetDateTime ate, int pagina, int tamanho) {
        if ((de == null) != (ate == null)) {
            throw new ParametroInvalidoException("Informe 'de' e 'ate' juntos.");
        }
        acesso.exigirLeituraDaAgenda(logado, profissionalId);
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("inicio", "id"));
        Page<Bloqueio> resultado = de == null
                ? bloqueios.findByEmpresaIdAndProfissionalId(logado.empresaId(), profissionalId, pedido)
                : bloqueios.findByEmpresaIdAndProfissionalIdAndInicioLessThanAndFimGreaterThan(
                        logado.empresaId(), profissionalId, ate.toInstant(), de.toInstant(), pedido);
        return PaginaResponse.de(resultado.map(BloqueioResponse::de));
    }

    @Transactional
    public BloqueioResponse cadastrar(UsuarioLogado logado, Long profissionalId, BloqueioRequest request) {
        Profissional profissional = acesso.exigirEscritaNaAgenda(logado, profissionalId);

        Instant inicio = request.inicio().toInstant();
        Instant fim = request.fim().toInstant();
        if (!inicio.isBefore(fim)) {
            throw new ParametroInvalidoException("O início do bloqueio deve ser anterior ao fim.");
        }

        // a exclusão do banco só olha a tabela de agendamentos; aqui quem impede a corrida é a trava
        profissionais.travarParaBloquear(profissionalId, logado.empresaId());
        if (agendamentos.existsByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
                logado.empresaId(), profissionalId, StatusDoAgendamento.CANCELADO, fim, inicio)) {
            throw ConflitoException.bloqueioSobreAgendamento();
        }

        Bloqueio novo = new Bloqueio(
                logado.empresaId(), profissionalId, inicio, fim, limparMotivo(request.motivo()), relogio.instant());
        BloqueioResponse salvo = BloqueioResponse.de(bloqueios.save(novo));
        auditoria.registrar("Bloqueou a agenda de " + descrever(profissional, novo));
        return salvo;
    }

    @Transactional
    public void remover(UsuarioLogado logado, Long profissionalId, Long bloqueioId) {
        Profissional profissional = acesso.exigirEscritaNaAgenda(logado, profissionalId);
        Bloqueio bloqueio = bloqueios
                .findByIdAndProfissionalIdAndEmpresaId(bloqueioId, profissionalId, logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::bloqueio);
        bloqueios.delete(bloqueio);
        auditoria.registrar("Removeu o bloqueio de " + descrever(profissional, bloqueio));
        espera.avisarVaga(logado.empresaId(), profissionalId, null, bloqueio.getInicio(), bloqueio.getFim());
    }

    private String descrever(Profissional profissional, Bloqueio bloqueio) {
        return "%s de %s a %s".formatted(
                profissional.getNome(), auditoria.hora(bloqueio.getInicio()), auditoria.hora(bloqueio.getFim()));
    }

    private static String limparMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            return null;
        }
        return motivo.strip();
    }
}
