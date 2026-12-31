package com.matheus.agendapro.agendamento.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agendamento.dto.EsperaRequest;
import com.matheus.agendapro.agendamento.dto.EsperaResponse;
import com.matheus.agendapro.agendamento.model.Agendamento;
import com.matheus.agendapro.agendamento.model.Espera;
import com.matheus.agendapro.agendamento.repository.EsperaRepository;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.cliente.model.Cliente;
import com.matheus.agendapro.cliente.repository.ClienteRepository;
import com.matheus.agendapro.notificacao.service.NotificacaoService;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.Restricoes;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

/**
 * A lista de espera. A vaga não é reservada para ninguém: todos os que cabem nela são avisados e marcam pelo
 * caminho normal, onde a exclusão do banco decide quem chegou primeiro.
 */
@Service
public class EsperaService {

    private final EsperaRepository esperas;
    private final ClienteRepository clientes;
    private final ProfissionalRepository profissionais;
    private final ServicoRepository servicos;
    private final AcessoAoProfissional acesso;
    private final DisponibilidadeService disponibilidade;
    private final NotificacaoService notificacoes;
    private final Clock relogio;

    public EsperaService(
            EsperaRepository esperas,
            ClienteRepository clientes,
            ProfissionalRepository profissionais,
            ServicoRepository servicos,
            AcessoAoProfissional acesso,
            DisponibilidadeService disponibilidade,
            NotificacaoService notificacoes,
            Clock relogio) {
        this.esperas = esperas;
        this.clientes = clientes;
        this.profissionais = profissionais;
        this.servicos = servicos;
        this.acesso = acesso;
        this.disponibilidade = disponibilidade;
        this.notificacoes = notificacoes;
        this.relogio = relogio;
    }

    @Transactional
    public EsperaResponse entrar(UsuarioLogado logado, EsperaRequest request) {
        Long empresaId = logado.empresaId();
        Cliente cliente = clienteLogado(logado);
        if (!cliente.isAtivo()) {
            throw new AccessDeniedException("A ficha deste cliente está desativada.");
        }
        Profissional profissional = acesso.buscar(empresaId, request.profissionalId());
        Servico servico = disponibilidade.exigirServicoDoProfissional(empresaId, profissional, request.servicoId());
        if (request.dia().isBefore(hoje(empresaId))) {
            throw new ParametroInvalidoException("Esse dia já passou.");
        }
        disponibilidade.exigirExpediente(profissional, servico, request.dia());

        try {
            return resposta(esperas.saveAndFlush(new Espera(
                    empresaId, cliente.getId(), profissional.getId(), servico.getId(), request.dia(),
                    relogio.instant())), profissional.getNome(), servico.getNome());
        } catch (DataIntegrityViolationException e) {
            if (Restricoes.violou(e, "uk_espera")) {
                throw ConflitoException.jaNaEspera();
            }
            throw e;
        }
    }

    /** De hoje em diante; o que já passou não interessa mais. */
    @Transactional(readOnly = true)
    public List<EsperaResponse> listar(UsuarioLogado logado) {
        Long empresaId = logado.empresaId();
        List<Espera> minhas = esperas.findByEmpresaIdAndClienteIdAndDiaGreaterThanEqualOrderByDiaAscIdAsc(
                empresaId, clienteLogado(logado).getId(), hoje(empresaId));
        Map<Long, String> nomesDosProfissionais = profissionais.findByEmpresaIdAndIdIn(
                        empresaId, minhas.stream().map(Espera::getProfissionalId).distinct().toList())
                .stream().collect(Collectors.toMap(Profissional::getId, Profissional::getNome));
        Map<Long, String> nomesDosServicos = servicos.findByEmpresaIdAndIdIn(
                        empresaId, minhas.stream().map(Espera::getServicoId).distinct().toList())
                .stream().collect(Collectors.toMap(Servico::getId, Servico::getNome));
        return minhas.stream()
                .map(espera -> resposta(espera, nomesDosProfissionais.get(espera.getProfissionalId()),
                        nomesDosServicos.get(espera.getServicoId())))
                .toList();
    }

    @Transactional
    public void sair(UsuarioLogado logado, Long id) {
        esperas.delete(esperas
                .findByIdAndEmpresaIdAndClienteId(id, logado.empresaId(), clienteLogado(logado).getId())
                .orElseThrow(RecursoNaoEncontradoException::espera));
    }

    /**
     * Avisa quem espera por algum dia do período que vagou e cabe nele. quemLiberou fica de fora: acabou de
     * abrir mão do horário (nulo quando foi a equipe que removeu um bloqueio). Nada aqui pode falhar por regra
     * de negócio, ou o cancelamento seria desfeito junto.
     */
    public void avisarVaga(Long empresaId, Long profissionalId, Long quemLiberou, Instant inicio, Instant fim) {
        ZoneId fuso = disponibilidade.fusoDaEmpresa(empresaId);
        List<Espera> doPeriodo = esperas.findByEmpresaIdAndProfissionalIdAndDiaBetweenOrderById(
                empresaId, profissionalId, inicio.atZone(fuso).toLocalDate(), fim.atZone(fuso).toLocalDate());
        if (doPeriodo.isEmpty()) {
            return;
        }
        Profissional profissional = acesso.buscar(empresaId, profissionalId);
        for (Espera espera : doPeriodo) {
            if (espera.getClienteId().equals(quemLiberou)) {
                continue;
            }
            Servico servico = servicos.findByIdAndEmpresaId(espera.getServicoId(), empresaId)
                    .orElseThrow(RecursoNaoEncontradoException::servico);
            Duration duracao = Duration.ofMinutes(servico.getDuracaoMinutos());
            disponibilidade.vagas(profissional, servico, espera.getDia()).stream()
                    .filter(vaga -> vaga.isBefore(fim) && vaga.plus(duracao).isAfter(inicio))
                    .findFirst()
                    .ifPresent(vaga -> {
                        notificacoes.avisarVaga(espera, vaga);
                        espera.registrarAviso(relogio.instant());
                    });
        }
    }

    /** Tira da lista quem conseguiu o que esperava. Devolve true se a pessoa tinha sido avisada de uma vaga. */
    boolean atender(Agendamento agendamento) {
        LocalDate dia = agendamento.getInicio()
                .atZone(disponibilidade.fusoDaEmpresa(agendamento.getEmpresaId())).toLocalDate();
        return esperas.findByEmpresaIdAndClienteIdAndProfissionalIdAndServicoIdAndDia(
                        agendamento.getEmpresaId(), agendamento.getClienteId(), agendamento.getProfissionalId(),
                        agendamento.getServicoId(), dia)
                .map(espera -> {
                    esperas.delete(espera);
                    return espera.getAvisadaEm() != null;
                })
                .orElse(false);
    }

    private LocalDate hoje(Long empresaId) {
        return relogio.instant().atZone(disponibilidade.fusoDaEmpresa(empresaId)).toLocalDate();
    }

    private Cliente clienteLogado(UsuarioLogado logado) {
        return clientes.findByUsuarioIdAndEmpresaId(logado.id(), logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::cliente);
    }

    private static EsperaResponse resposta(Espera espera, String profissionalNome, String servicoNome) {
        return new EsperaResponse(
                espera.getId(), espera.getProfissionalId(), profissionalNome, espera.getServicoId(), servicoNome,
                espera.getDia());
    }
}
