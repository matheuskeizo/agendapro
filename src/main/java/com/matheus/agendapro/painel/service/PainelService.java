package com.matheus.agendapro.painel.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.painel.dto.NumerosDoPainel;
import com.matheus.agendapro.painel.dto.PainelResponse;
import com.matheus.agendapro.painel.dto.PainelResponse.NumerosDoProfissional;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

/** Uma consulta só: o banco soma por profissional, e o total é a soma das linhas. */
@Service
public class PainelService {

    private static final String POR_PROFISSIONAL = """
            SELECT p.id, p.nome,
                   count(*) FILTER (WHERE a.status = 'CONCLUIDO') AS concluidos,
                   coalesce(sum(a.preco) FILTER (WHERE a.status = 'CONCLUIDO'), 0) AS faturado,
                   count(*) FILTER (WHERE a.status = 'AGENDADO' AND a.fim > :agora) AS previstos,
                   coalesce(sum(a.preco) FILTER (WHERE a.status = 'AGENDADO' AND a.fim > :agora), 0) AS valor_previsto,
                   count(*) FILTER (WHERE a.status = 'AGENDADO' AND a.fim <= :agora) AS sem_baixa,
                   count(*) FILTER (WHERE a.status = 'FALTOU') AS faltas,
                   coalesce(sum(a.preco) FILTER (WHERE a.status = 'FALTOU'), 0) AS perdido_em_faltas,
                   count(*) FILTER (WHERE a.status = 'CANCELADO') AS cancelados,
                   count(*) FILTER (WHERE a.da_espera AND a.status IN ('AGENDADO', 'CONCLUIDO')) AS recuperados,
                   coalesce(sum(a.preco) FILTER (WHERE a.da_espera AND a.status IN ('AGENDADO', 'CONCLUIDO')), 0)
                       AS valor_recuperado
            FROM agendamento a
            JOIN profissional p ON p.id = a.profissional_id
            WHERE a.empresa_id = :empresaId AND a.inicio >= :de AND a.inicio < :ate
            GROUP BY p.id, p.nome
            ORDER BY p.nome, p.id
            """;

    private final JdbcClient banco;
    private final EmpresaRepository empresas;
    private final Clock relogio;

    public PainelService(JdbcClient banco, EmpresaRepository empresas, Clock relogio) {
        this.banco = banco;
        this.empresas = empresas;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PainelResponse consultar(Long empresaId, LocalDate de, LocalDate ate) {
        if (de.isAfter(ate)) {
            throw new ParametroInvalidoException("O dia inicial deve ser anterior ou igual ao dia final.");
        }
        ZoneId fuso = ZoneId.of(empresas.findById(empresaId)
                .orElseThrow(RecursoNaoEncontradoException::empresa).getFusoHorario());

        List<NumerosDoProfissional> linhas = banco.sql(POR_PROFISSIONAL)
                .param("empresaId", empresaId)
                // o driver do PostgreSQL recebe OffsetDateTime, não Instant
                .param("agora", relogio.instant().atOffset(ZoneOffset.UTC))
                .param("de", de.atStartOfDay(fuso).toOffsetDateTime())
                .param("ate", ate.plusDays(1).atStartOfDay(fuso).toOffsetDateTime())
                .query((linha, numero) -> new NumerosDoProfissional(
                        linha.getLong("id"), linha.getString("nome"), new NumerosDoPainel(
                                linha.getLong("concluidos"), linha.getBigDecimal("faturado"),
                                linha.getLong("previstos"), linha.getBigDecimal("valor_previsto"),
                                linha.getLong("sem_baixa"),
                                linha.getLong("faltas"), linha.getBigDecimal("perdido_em_faltas"),
                                linha.getLong("cancelados"),
                                linha.getLong("recuperados"), linha.getBigDecimal("valor_recuperado"))))
                .list();
        NumerosDoPainel total = linhas.stream()
                .map(NumerosDoProfissional::numeros).reduce(NumerosDoPainel.ZERO, NumerosDoPainel::mais);
        return new PainelResponse(de, ate, total, linhas);
    }
}
