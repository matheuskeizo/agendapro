package com.matheus.agendapro.agenda.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agenda.dto.BloqueioRequest;
import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.model.Bloqueio;
import com.matheus.agendapro.agenda.repository.BloqueioRepository;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.service.AcessoAoProfissional;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

/**
 * Bloqueios podem se sobrepor (duas folgas que se cruzam não fazem mal). O conflito com agendamentos
 * já marcados só passa a existir na fase 3, quando os agendamentos existirem.
 */
@Service
public class BloqueioService {

    private final BloqueioRepository bloqueios;
    private final AcessoAoProfissional acesso;
    private final Clock relogio;

    public BloqueioService(BloqueioRepository bloqueios, AcessoAoProfissional acesso, Clock relogio) {
        this.bloqueios = bloqueios;
        this.acesso = acesso;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PaginaResponse<BloqueioResponse> listar(UsuarioLogado logado, Long profissionalId, int pagina, int tamanho) {
        acesso.exigirLeituraDaAgenda(logado, profissionalId);
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.by("inicio", "id"));
        Page<Bloqueio> resultado =
                bloqueios.findByEmpresaIdAndProfissionalId(logado.empresaId(), profissionalId, pedido);
        return PaginaResponse.de(resultado.map(BloqueioResponse::de));
    }

    @Transactional
    public BloqueioResponse cadastrar(UsuarioLogado logado, Long profissionalId, BloqueioRequest request) {
        acesso.exigirEscritaNaAgenda(logado, profissionalId);

        Instant inicio = request.inicio().toInstant();
        Instant fim = request.fim().toInstant();
        if (!inicio.isBefore(fim)) {
            throw new ParametroInvalidoException("O início do bloqueio deve ser anterior ao fim.");
        }

        Bloqueio novo = new Bloqueio(
                logado.empresaId(), profissionalId, inicio, fim, limparMotivo(request.motivo()), relogio.instant());
        return BloqueioResponse.de(bloqueios.save(novo));
    }

    @Transactional
    public void remover(UsuarioLogado logado, Long profissionalId, Long bloqueioId) {
        acesso.exigirEscritaNaAgenda(logado, profissionalId);
        Bloqueio bloqueio = bloqueios
                .findByIdAndProfissionalIdAndEmpresaId(bloqueioId, profissionalId, logado.empresaId())
                .orElseThrow(RecursoNaoEncontradoException::bloqueio);
        bloqueios.delete(bloqueio);
    }

    private static String limparMotivo(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            return null;
        }
        return motivo.strip();
    }
}
