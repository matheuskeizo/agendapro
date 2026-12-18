package com.matheus.agendapro.profissional.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.model.Profissional;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.usuario.model.Papel;

/**
 * A segunda camada de permissão. O SegurancaConfig decide por papel e URL (quem pode chegar na rota);
 * aqui se decide o que depende do dado: o profissional só mexe na própria agenda.
 *
 * Primeiro procura o profissional dentro da empresa do token (outra empresa dá 404) e só depois olha o
 * papel (profissional de outro colega da mesma empresa dá 403).
 */
@Component
public class AcessoAoProfissional {

    private final ProfissionalRepository profissionais;

    public AcessoAoProfissional(ProfissionalRepository profissionais) {
        this.profissionais = profissionais;
    }

    public Profissional buscar(Long empresaId, Long profissionalId) {
        return profissionais.findByIdAndEmpresaId(profissionalId, empresaId)
                .orElseThrow(RecursoNaoEncontradoException::profissional);
    }

    /** Admin mexe na agenda de qualquer profissional; o profissional, só na própria. */
    public Profissional exigirEscritaNaAgenda(UsuarioLogado logado, Long profissionalId) {
        Profissional profissional = buscar(logado.empresaId(), profissionalId);
        if (logado.papel() == Papel.ADMIN || ehOProprio(logado, profissional)) {
            return profissional;
        }
        throw new AccessDeniedException("Só o admin ou o próprio profissional altera esta agenda.");
    }

    /** Como a escrita, mais a recepção, que precisa ver a agenda de todos. */
    public Profissional exigirLeituraDaAgenda(UsuarioLogado logado, Long profissionalId) {
        Profissional profissional = buscar(logado.empresaId(), profissionalId);
        if (logado.papel() == Papel.ADMIN || logado.papel() == Papel.RECEPCAO || ehOProprio(logado, profissional)) {
            return profissional;
        }
        throw new AccessDeniedException("Você só vê a própria agenda.");
    }

    private static boolean ehOProprio(UsuarioLogado logado, Profissional profissional) {
        return logado.papel() == Papel.PROFISSIONAL
                && profissional.getUsuarioId() != null
                && profissional.getUsuarioId().equals(logado.id());
    }
}
