package com.matheus.agendapro.profissional.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.auditoria.service.AuditoriaService;
import com.matheus.agendapro.auditoria.service.Mudancas;
import com.matheus.agendapro.profissional.dto.ProfissionalRequest;
import com.matheus.agendapro.profissional.dto.ProfissionalResponse;
import com.matheus.agendapro.profissional.dto.ServicosDoProfissionalRequest;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.model.ProfissionalServico;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.profissional.repository.ProfissionalServicoRepository;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.Restricoes;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.matheus.agendapro.usuario.repository.UsuarioRepository;

@Service
public class ProfissionalService {

    private static final String RESTRICAO_USUARIO = "uk_profissional_usuario";

    private final ProfissionalRepository profissionais;
    private final ProfissionalServicoRepository vinculos;
    private final ServicoRepository servicos;
    private final UsuarioRepository usuarios;
    private final Clock relogio;
    private final AuditoriaService auditoria;

    public ProfissionalService(
            ProfissionalRepository profissionais,
            ProfissionalServicoRepository vinculos,
            ServicoRepository servicos,
            UsuarioRepository usuarios,
            Clock relogio, AuditoriaService auditoria) {
        this.profissionais = profissionais;
        this.vinculos = vinculos;
        this.servicos = servicos;
        this.usuarios = usuarios;
        this.relogio = relogio;
        this.auditoria = auditoria;
    }

    @Transactional
    public ProfissionalResponse cadastrar(Long empresaId, ProfissionalRequest request) {
        Long usuarioId = validarUsuario(empresaId, request.usuarioId(), null);
        Profissional novo = new Profissional(empresaId, request.nome().strip(), usuarioId, relogio.instant());
        if (request.ativo() != null) {
            novo.definirAtivo(request.ativo());
        }
        ProfissionalResponse salvo = ProfissionalResponse.de(salvar(novo), List.of());
        auditoria.registrar("Cadastrou o profissional " + salvo.nome());
        return salvo;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ProfissionalResponse> listar(Long empresaId, Boolean ativo, int pagina, int tamanho) {
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("nome", "id"));
        Page<Profissional> resultado = ativo == null
                ? profissionais.findByEmpresaId(empresaId, pedido)
                : profissionais.findByEmpresaIdAndAtivo(empresaId, ativo, pedido);

        // uma consulta só para os serviços de todos os profissionais da página
        List<Long> ids = resultado.getContent().stream().map(Profissional::getId).toList();
        Map<Long, List<Long>> servicosPorProfissional = new HashMap<>();
        if (!ids.isEmpty()) {
            for (ProfissionalServico vinculo : vinculos.findByEmpresaIdAndProfissionalIdIn(empresaId, ids)) {
                servicosPorProfissional
                        .computeIfAbsent(vinculo.getProfissionalId(), chave -> new ArrayList<>())
                        .add(vinculo.getServicoId());
            }
        }
        return PaginaResponse.de(resultado.map(profissional -> ProfissionalResponse.de(
                profissional, ordenados(servicosPorProfissional.getOrDefault(profissional.getId(), List.of())))));
    }

    @Transactional(readOnly = true)
    public ProfissionalResponse buscar(Long empresaId, Long id) {
        return responder(buscarOuFalhar(empresaId, id));
    }

    @Transactional
    public ProfissionalResponse atualizar(Long empresaId, Long id, ProfissionalRequest request) {
        Profissional profissional = buscarOuFalhar(empresaId, id);
        Long usuarioId = validarUsuario(empresaId, request.usuarioId(), id);
        String nomeAntes = profissional.getNome();
        Long loginAntes = profissional.getUsuarioId();
        boolean ativoAntes = profissional.isAtivo();
        profissional.atualizar(request.nome().strip(), usuarioId);
        if (request.ativo() != null) {
            profissional.definirAtivo(request.ativo());
        }
        ProfissionalResponse salvo = responder(salvar(profissional));
        Mudancas mudancas = new Mudancas()
                .se(!nomeAntes.equals(salvo.nome()), "nome (era %s)".formatted(nomeAntes))
                .campo("login", loginAntes, usuarioId)
                .ativo(ativoAntes, salvo.ativo());
        if (!mudancas.vazia()) {
            auditoria.registrar("Alterou o profissional %s: %s".formatted(salvo.nome(), mudancas));
        }
        return salvo;
    }

    @Transactional
    public ProfissionalResponse definirServicos(Long empresaId, Long id, ServicosDoProfissionalRequest request) {
        Profissional profissional = buscarOuFalhar(empresaId, id);
        Set<Long> desejados = new LinkedHashSet<>(request.servicoIds());
        List<Servico> escolhidos = desejados.isEmpty()
                ? List.of() : servicos.findByEmpresaIdAndIdIn(empresaId, desejados);
        if (escolhidos.size() != desejados.size()) {
            throw new ParametroInvalidoException("Um ou mais serviços informados não existem nesta empresa.");
        }

        List<ProfissionalServico> atuais = vinculos.findByEmpresaIdAndProfissionalId(empresaId, id);
        Set<Long> jaVinculados = atuais.stream().map(ProfissionalServico::getServicoId).collect(Collectors.toSet());
        // só o que mudou: apagar e regravar o mesmo par bateria na restrição de unicidade
        List<ProfissionalServico> remover = atuais.stream()
                .filter(vinculo -> !desejados.contains(vinculo.getServicoId()))
                .toList();
        List<ProfissionalServico> adicionar = desejados.stream()
                .filter(servicoId -> !jaVinculados.contains(servicoId))
                .map(servicoId -> new ProfissionalServico(empresaId, id, servicoId))
                .toList();
        vinculos.deleteAll(remover);
        vinculos.saveAll(adicionar);
        if (!remover.isEmpty() || !adicionar.isEmpty()) {
            auditoria.registrar("Definiu os serviços de %s: %s".formatted(profissional.getNome(), escolhidos.isEmpty()
                    ? "nenhum" : escolhidos.stream().map(Servico::getNome).sorted().collect(Collectors.joining(", "))));
        }
        return ProfissionalResponse.de(profissional, ordenados(desejados));
    }

    private Profissional buscarOuFalhar(Long empresaId, Long id) {
        return profissionais.findByIdAndEmpresaId(id, empresaId).orElseThrow(RecursoNaoEncontradoException::profissional);
    }

    private ProfissionalResponse responder(Profissional profissional) {
        List<Long> servicoIds = vinculos.findByEmpresaIdAndProfissionalId(profissional.getEmpresaId(), profissional.getId())
                .stream()
                .map(ProfissionalServico::getServicoId)
                .toList();
        return ProfissionalResponse.de(profissional, ordenados(servicoIds));
    }

    private Profissional salvar(Profissional profissional) {
        try {
            return profissionais.saveAndFlush(profissional);
        } catch (DataIntegrityViolationException e) {
            // corrida entre dois pedidos para o mesmo usuário: a restrição única do banco desempata
            if (Restricoes.violou(e, RESTRICAO_USUARIO)) {
                throw ConflitoException.usuarioJaVinculado();
            }
            throw e;
        }
    }

    /** O usuário ligado precisa existir nesta empresa, ter papel PROFISSIONAL e não estar com outro profissional. */
    private Long validarUsuario(Long empresaId, Long usuarioId, Long idDoProprio) {
        if (usuarioId == null) {
            return null;
        }
        Usuario usuario = usuarios.findByIdAndEmpresaId(usuarioId, empresaId)
                .orElseThrow(() -> new ParametroInvalidoException("Não existe usuário com esse id nesta empresa."));
        if (usuario.getPapel() != Papel.PROFISSIONAL) {
            throw new ParametroInvalidoException("O usuário vinculado precisa ter o papel PROFISSIONAL.");
        }
        profissionais.findByUsuarioIdAndEmpresaId(usuarioId, empresaId)
                .filter(outro -> !outro.getId().equals(idDoProprio))
                .ifPresent(outro -> {
                    throw ConflitoException.usuarioJaVinculado();
                });
        return usuarioId;
    }

    private static List<Long> ordenados(Collection<Long> ids) {
        return ids.stream().sorted().toList();
    }
}
