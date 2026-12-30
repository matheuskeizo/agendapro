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
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.Restricoes;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;

/**
 * Marca, remarca e encerra horários. Quem garante que dois agendamentos não se sobrepõem é a restrição de
 * exclusão do banco; a DisponibilidadeService só recusa cedo, com uma mensagem melhor.
 */
@Service
public class AgendamentoService {

    private static final String RESTRICAO_SOBREPOSICAO = "ex_agendamento_sem_sobreposicao";

    private final AgendamentoRepository agendamentos;
    private final ProfissionalRepository profissionais;
    private final ClienteRepository clientes;
    private final ServicoRepository servicos;
    private final AcessoAoProfissional acesso;
    private final DisponibilidadeService disponibilidade;
    private final EsperaService espera;
    private final NotificacaoService notificacoes;
    private final AgendamentoProperties propriedades;
    private final Clock relogio;
    private final AuditoriaService auditoria;

    public AgendamentoService(
            AgendamentoRepository agendamentos,
            ProfissionalRepository profissionais,
            ClienteRepository clientes,
            ServicoRepository servicos,
            AcessoAoProfissional acesso,
            DisponibilidadeService disponibilidade,
            EsperaService espera,
            NotificacaoService notificacoes,
            AgendamentoProperties propriedades,
            Clock relogio, AuditoriaService auditoria) {
        this.agendamentos = agendamentos;
        this.profissionais = profissionais;
        this.clientes = clientes;
        this.servicos = servicos;
        this.acesso = acesso;
        this.disponibilidade = disponibilidade;
        this.espera = espera;
        this.notificacoes = notificacoes;
        this.propriedades = propriedades;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    @Transactional
    public AgendamentoResponse agendar(UsuarioLogado logado, AgendamentoRequest request) {
        Long empresaId = logado.empresaId();
        // a trava vem antes de qualquer outra leitura do profissional: depois, o Hibernate devolveria a cópia antiga
        Profissional profissional = travarProfissional(empresaId, request.profissionalId());
        if (logado.papel() == Papel.PROFISSIONAL) {
            acesso.exigirEscritaNaAgenda(logado, profissional.getId());
        }
        Servico servico = disponibilidade.exigirServicoDoProfissional(empresaId, profissional, request.servicoId());
        Cliente cliente = clienteDoPedido(logado, request.clienteId());

        Instant inicio = request.inicio().toInstant();
        Duration duracao = Duration.ofMinutes(servico.getDuracaoMinutos());
        disponibilidade.exigirLivre(profissional, inicio, duracao, null);

        Agendamento marcado = gravar(new Agendamento(
                empresaId, profissional.getId(), cliente.getId(), servico.getId(), inicio, inicio.plus(duracao),
                servico.getPreco(), relogio.instant()));
        if (espera.atender(marcado)) {
            marcado.marcarComoDaEspera();
        }
        notificacoes.confirmar(marcado);
        AgendamentoResponse resposta = responder(logado, marcado);
        auditoria.registrar("Marcou %s em %s".formatted(descrever(resposta), auditoria.hora(resposta.inicio())));
        return resposta;
    }

    @Transactional(readOnly = true)
    public AgendamentoResponse buscar(UsuarioLogado logado, Long id) {
        Agendamento agendamento = agendamentos.findByIdAndEmpresaId(id, logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::agendamento);
        exigirAcesso(logado, agendamento);
        return responder(logado, agendamento);
    }

    /** de e ate são dias inteiros no fuso da empresa. O profissional e o cliente recebem só os seus. */
    @Transactional(readOnly = true)
    public PaginaResponse<AgendamentoResponse> listar(
            UsuarioLogado logado, LocalDate de, LocalDate ate, Long profissionalId, int pagina, int tamanho) {
        if (de.isAfter(ate)) {
            throw new ParametroInvalidoException("O dia inicial deve ser anterior ou igual ao dia final.");
        }
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("inicio", "id"));
        Long empresaId = logado.empresaId();

        Long soDoProfissional = profissionalId;
        Long soDoCliente = null;
        if (logado.papel() == Papel.CLIENTE) {
            soDoCliente = clienteLogado(logado).getId();
        } else if (profissionalId != null) {
            acesso.exigirLeituraDaAgenda(logado, profissionalId);
        } else if (logado.papel() == Papel.PROFISSIONAL) {
            soDoProfissional = profissionais.findByUsuarioIdAndEmpresaId(logado.id(), empresaId)
                    .orElseThrow(() -> new AccessDeniedException("Seu login não está ligado a uma agenda."))
                    .getId();
        }

        ZoneId fuso = disponibilidade.fusoDaEmpresa(empresaId);
        Page<Agendamento> resultado = agendamentos.listar(
                empresaId, de.atStartOfDay(fuso).toInstant(), ate.plusDays(1).atStartOfDay(fuso).toInstant(),
                soDoProfissional, soDoCliente, pedido);
        Nomes nomes = nomesDe(empresaId, resultado.getContent());
        return PaginaResponse.de(resultado.map(agendamento -> resposta(logado, agendamento, nomes)));
    }

    @Transactional
    public AgendamentoResponse cancelar(UsuarioLogado logado, Long id) {
        Agendamento agendamento = travarEmAberto(logado, id);
        exigirAntecedencia(logado, agendamento);
        agendamento.mudarStatus(StatusDoAgendamento.CANCELADO);
        notificacoes.avisarCancelamento(agendamento);
        avisarVaga(agendamento, agendamento.getInicio(), agendamento.getFim());
        AgendamentoResponse resposta = responder(logado, agendamento);
        auditoria.registrar("Cancelou %s em %s".formatted(descrever(resposta), auditoria.hora(resposta.inicio())));
        return resposta;
    }

    /** Muda só o início: profissional, serviço, preço e duração são os de quando o horário foi marcado. */
    @Transactional
    public AgendamentoResponse remarcar(UsuarioLogado logado, Long id, RemarcacaoRequest request) {
        Agendamento agendamento = travarEmAberto(logado, id);
        exigirAntecedencia(logado, agendamento);

        Profissional profissional = travarProfissional(logado.empresaId(), agendamento.getProfissionalId());
        Instant inicio = request.inicio().toInstant();
        Duration duracao = Duration.between(agendamento.getInicio(), agendamento.getFim());
        disponibilidade.exigirLivre(profissional, inicio, duracao, id);

        Instant inicioAntigo = agendamento.getInicio();
        Instant fimAntigo = agendamento.getFim();
        agendamento.remarcar(inicio, inicio.plus(duracao));
        gravar(agendamento);
        notificacoes.avisarRemarcacao(agendamento);
        avisarVaga(agendamento, inicioAntigo, fimAntigo);
        AgendamentoResponse resposta = responder(logado, agendamento);
        auditoria.registrar("Remarcou %s, de %s para %s".formatted(
                descrever(resposta), auditoria.hora(inicioAntigo), auditoria.hora(resposta.inicio())));
        return resposta;
    }

    private void avisarVaga(Agendamento agendamento, Instant inicio, Instant fim) {
        espera.avisarVaga(agendamento.getEmpresaId(), agendamento.getProfissionalId(), agendamento.getClienteId(),
                inicio, fim);
    }

    @Transactional
    public AgendamentoResponse concluir(UsuarioLogado logado, Long id) {
        return encerrar(logado, id, StatusDoAgendamento.CONCLUIDO);
    }

    @Transactional
    public AgendamentoResponse marcarFalta(UsuarioLogado logado, Long id) {
        return encerrar(logado, id, StatusDoAgendamento.FALTOU);
    }

    private AgendamentoResponse encerrar(UsuarioLogado logado, Long id, StatusDoAgendamento status) {
        Agendamento agendamento = travarEmAberto(logado, id);
        if (agendamento.getInicio().isAfter(relogio.instant())) {
            throw ConflitoException.agendamentoNaoIniciado();
        }
        agendamento.mudarStatus(status);
        AgendamentoResponse resposta = responder(logado, agendamento);
        auditoria.registrar("%s %s em %s".formatted(
                status == StatusDoAgendamento.CONCLUIDO ? "Concluiu" : "Registrou falta em",
                descrever(resposta), auditoria.hora(resposta.inicio())));
        return resposta;
    }

    // ---------- regras ----------

    /** Trava a linha até o fim da transação: cancelar e remarcar ao mesmo tempo viram um depois do outro. */
    private Agendamento travarEmAberto(UsuarioLogado logado, Long id) {
        Agendamento agendamento = agendamentos.travar(id, logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::agendamento);
        exigirAcesso(logado, agendamento);
        if (agendamento.getStatus() != StatusDoAgendamento.AGENDADO) {
            throw ConflitoException.agendamentoEncerrado();
        }
        return agendamento;
    }

    private Profissional travarProfissional(Long empresaId, Long profissionalId) {
        return profissionais.travarParaAgendar(profissionalId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::profissional);
    }

    private void exigirAcesso(UsuarioLogado logado, Agendamento agendamento) {
        if (logado.papel() == Papel.CLIENTE) {
            // 404 e não 403: um cliente não precisa saber que o horário de outro existe
            if (!agendamento.getClienteId().equals(clienteLogado(logado).getId())) {
                throw RecursoNaoEncontradoException.agendamento();
            }
            return;
        }
        acesso.exigirLeituraDaAgenda(logado, agendamento.getProfissionalId());
    }

    private void exigirAntecedencia(UsuarioLogado logado, Agendamento agendamento) {
        if (logado.papel() != Papel.CLIENTE) {
            return;
        }
        Duration falta = Duration.between(relogio.instant(), agendamento.getInicio());
        if (falta.compareTo(propriedades.antecedenciaMinima()) < 0) {
            throw ConflitoException.antecedenciaMinima();
        }
    }

    private Cliente clienteDoPedido(UsuarioLogado logado, Long clienteId) {
        if (logado.papel() == Papel.CLIENTE) {
            Cliente proprio = clienteLogado(logado);
            if (clienteId != null && !clienteId.equals(proprio.getId())) {
                throw new ParametroInvalidoException("Você só pode agendar para si.");
            }
            if (!proprio.isAtivo()) {
                throw new AccessDeniedException("A ficha deste cliente está desativada.");
            }
            return proprio;
        }
        if (clienteId == null) {
            throw new ParametroInvalidoException("Informe o cliente do agendamento.");
        }
        Cliente cliente = clientes.findByIdAndEmpresaId(clienteId, logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::cliente);
        if (!cliente.isAtivo()) {
            throw new ParametroInvalidoException("Esse cliente está desativado.");
        }
        return cliente;
    }

    private Cliente clienteLogado(UsuarioLogado logado) {
        return clientes.findByUsuarioIdAndEmpresaId(logado.id(), logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::cliente);
    }

    private Agendamento gravar(Agendamento agendamento) {
        try {
            return agendamentos.saveAndFlush(agendamento);
        } catch (DataIntegrityViolationException e) {
            // duas requisições juntas passam pela checagem; a exclusão do banco deixa só uma gravar
            if (Restricoes.violou(e, RESTRICAO_SOBREPOSICAO)) {
                throw ConflitoException.horarioOcupado();
            }
            throw e;
        } catch (PessimisticLockingFailureException e) {
            // as duas gravaram e ficaram esperando uma pela outra: o banco encerra uma por deadlock
            throw ConflitoException.horarioOcupado();
        }
    }

    // ---------- resposta ----------

    private record Nomes(Map<Long, String> profissionais, Map<Long, String> clientes, Map<Long, String> servicos) {
    }

    private AgendamentoResponse responder(UsuarioLogado logado, Agendamento agendamento) {
        return resposta(logado, agendamento, nomesDe(logado.empresaId(), List.of(agendamento)));
    }

    private static String descrever(AgendamentoResponse agendamento) {
        return "%s de %s com %s".formatted(
                agendamento.servicoNome(), agendamento.clienteNome(), agendamento.profissionalNome());
    }

    /** Uma consulta por tabela para a página inteira. */
    private Nomes nomesDe(Long empresaId, List<Agendamento> lista) {
        return new Nomes(
                profissionais.findByEmpresaIdAndIdIn(
                                empresaId, lista.stream().map(Agendamento::getProfissionalId).distinct().toList())
                        .stream().collect(Collectors.toMap(Profissional::getId, Profissional::getNome)),
                clientes.findByEmpresaIdAndIdIn(
                                empresaId, lista.stream().map(Agendamento::getClienteId).distinct().toList())
                        .stream().collect(Collectors.toMap(Cliente::getId, Cliente::getNome)),
                servicos.findByEmpresaIdAndIdIn(
                                empresaId, lista.stream().map(Agendamento::getServicoId).distinct().toList())
                        .stream().collect(Collectors.toMap(Servico::getId, Servico::getNome)));
    }

    private static AgendamentoResponse resposta(UsuarioLogado logado, Agendamento agendamento, Nomes nomes) {
        return new AgendamentoResponse(
                agendamento.getId(),
                agendamento.getProfissionalId(),
                nomes.profissionais().get(agendamento.getProfissionalId()),
                logado.papel() == Papel.PROFISSIONAL ? null : agendamento.getClienteId(),
                nomes.clientes().get(agendamento.getClienteId()),
                agendamento.getServicoId(),
                nomes.servicos().get(agendamento.getServicoId()),
                agendamento.getInicio(),
                agendamento.getFim(),
                agendamento.getPreco(),
                agendamento.getStatus());
    }
}
