package com.matheus.agendapro.agendamento.service;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.agenda.dto.BloqueioResponse;
import com.matheus.agendapro.agenda.dto.HorarioResponse;
import com.matheus.agendapro.agenda.repository.BloqueioRepository;
import com.matheus.agendapro.agenda.repository.HorarioDeTrabalhoRepository;
import com.matheus.agendapro.agendamento.dto.AgendaResponse;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.profissional.repository.ProfissionalRepository;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.usuario.model.Papel;

/** A equipe inteira em duas consultas, em vez de duas requisições por profissional. */
@Service
public class AgendaService {

    private static final int MAXIMO_DE_DIAS = 31;

    private final HorarioDeTrabalhoRepository horarios;
    private final BloqueioRepository bloqueios;
    private final ProfissionalRepository profissionais;
    private final DisponibilidadeService disponibilidade;

    public AgendaService(
            HorarioDeTrabalhoRepository horarios, BloqueioRepository bloqueios, ProfissionalRepository profissionais,
            DisponibilidadeService disponibilidade) {
        this.horarios = horarios;
        this.bloqueios = bloqueios;
        this.profissionais = profissionais;
        this.disponibilidade = disponibilidade;
    }

    /** O profissional só recebe a própria agenda. Os dias são os da empresa. */
    @Transactional(readOnly = true)
    public AgendaResponse consultar(UsuarioLogado logado, LocalDate de, LocalDate ate) {
        if (de.isAfter(ate) || !ate.isBefore(de.plusDays(MAXIMO_DE_DIAS))) {
            throw new ParametroInvalidoException("Informe um período de 1 a " + MAXIMO_DE_DIAS + " dias.");
        }
        Long empresaId = logado.empresaId();
        Long soDoProfissional = null;
        if (logado.papel() == Papel.PROFISSIONAL) {
            soDoProfissional = profissionais.findByUsuarioIdAndEmpresaId(logado.id(), empresaId)
                    .orElseThrow(() -> new AccessDeniedException("Seu login não está ligado a uma agenda."))
                    .getId();
        }
        ZoneId fuso = disponibilidade.fusoDaEmpresa(empresaId);
        return new AgendaResponse(
                horarios.daAgenda(empresaId, soDoProfissional).stream().map(HorarioResponse::de).toList(),
                bloqueios.daAgenda(
                                empresaId, soDoProfissional, de.atStartOfDay(fuso).toInstant(),
                                ate.plusDays(1).atStartOfDay(fuso).toInstant())
                        .stream().map(BloqueioResponse::de).toList());
    }
}
