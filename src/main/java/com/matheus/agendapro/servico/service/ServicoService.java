package com.matheus.agendapro.servico.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.servico.dto.ServicoRequest;
import com.matheus.agendapro.servico.dto.ServicoResponse;
import com.matheus.agendapro.servico.model.Servico;
import com.matheus.agendapro.servico.repository.ServicoRepository;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.Restricoes;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

@Service
public class ServicoService {

    private static final String RESTRICAO_NOME = "uk_servico_empresa_nome";

    private final ServicoRepository servicos;
    private final Clock relogio;

    public ServicoService(ServicoRepository servicos, Clock relogio) {
        this.servicos = servicos;
        this.relogio = relogio;
    }

    @Transactional
    public ServicoResponse cadastrar(Long empresaId, ServicoRequest request) {
        String nome = request.nome().strip();
        if (servicos.existsByEmpresaIdAndNomeIgnoreCase(empresaId, nome)) {
            throw ConflitoException.nomeDeServicoEmUso();
        }
        Servico novo = new Servico(
                empresaId, nome, request.duracaoMinutos(), arredondar(request.preco()), relogio.instant());
        if (request.ativo() != null) {
            novo.definirAtivo(request.ativo());
        }
        return salvar(novo);
    }

    @Transactional(readOnly = true)
    public PaginaResponse<ServicoResponse> listar(Long empresaId, Boolean ativo, int pagina, int tamanho) {
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("nome", "id"));
        Page<Servico> resultado = ativo == null
                ? servicos.findByEmpresaId(empresaId, pedido)
                : servicos.findByEmpresaIdAndAtivo(empresaId, ativo, pedido);
        return PaginaResponse.de(resultado.map(ServicoResponse::de));
    }

    @Transactional(readOnly = true)
    public ServicoResponse buscar(Long empresaId, Long id) {
        return ServicoResponse.de(servicos.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::servico));
    }

    @Transactional
    public ServicoResponse atualizar(Long empresaId, Long id, ServicoRequest request) {
        Servico servico = servicos.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::servico);
        String nome = request.nome().strip();
        if (servicos.existsByEmpresaIdAndNomeIgnoreCaseAndIdNot(empresaId, nome, id)) {
            throw ConflitoException.nomeDeServicoEmUso();
        }
        servico.atualizar(nome, request.duracaoMinutos(), arredondar(request.preco()));
        if (request.ativo() != null) {
            servico.definirAtivo(request.ativo());
        }
        return salvar(servico);
    }

    private ServicoResponse salvar(Servico servico) {
        try {
            return ServicoResponse.de(servicos.saveAndFlush(servico));
        } catch (DataIntegrityViolationException e) {
            // corrida entre duas requisições com o mesmo nome: o índice único do banco desempata
            if (Restricoes.violou(e, RESTRICAO_NOME)) {
                throw ConflitoException.nomeDeServicoEmUso();
            }
            throw e;
        }
    }

    private static BigDecimal arredondar(BigDecimal preco) {
        return preco.setScale(2, RoundingMode.HALF_UP);
    }
}
