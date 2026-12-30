package com.matheus.agendapro.agendamento.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.matheus.agendapro.agendamento.model.Agendamento;
import com.matheus.agendapro.agendamento.model.StatusDoAgendamento;

import jakarta.persistence.LockModeType;

/** Todo método recebe o empresaId: nenhuma consulta olha agendamentos de outra empresa. */
public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    /** Os agendamentos que cruzam [de, ate), menos os do status informado. Primeiro o fim da janela, depois o início. */
    List<Agendamento> findByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
            Long empresaId, Long profissionalId, StatusDoAgendamento status, Instant ate, Instant de);

    Optional<Agendamento> findByIdAndEmpresaId(Long id, Long empresaId);

    /** Trava exclusiva na linha, até o fim da transação. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agendamento a where a.id = :id and a.empresaId = :empresaId")
    Optional<Agendamento> travar(@Param("id") Long id, @Param("empresaId") Long empresaId);

    /** Os que começam em [de, ate). profissionalId e clienteId nulos não filtram. */
    @Query("""
            select a from Agendamento a
            where a.empresaId = :empresaId
              and a.inicio >= :de and a.inicio < :ate
              and (:profissionalId is null or a.profissionalId = :profissionalId)
              and (:clienteId is null or a.clienteId = :clienteId)
            """)
    Page<Agendamento> listar(
            @Param("empresaId") Long empresaId,
            @Param("de") Instant de,
            @Param("ate") Instant ate,
            @Param("profissionalId") Long profissionalId,
            @Param("clienteId") Long clienteId,
            Pageable pageable);

    boolean existsByEmpresaIdAndProfissionalIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
            Long empresaId, Long profissionalId, StatusDoAgendamento status, Instant ate, Instant de);

    /**
     * Os que começam em (agora, ate] e ainda pedem lembrete, de todas as empresas: só a tarefa agendada usa.
     * Fica de fora quem já recebeu algum aviso dentro da antecedência: um lembrete, ou a confirmação de um
     * horário marcado em cima da hora.
     */
    @Query(nativeQuery = true, value = """
            SELECT a.* FROM agendamento a
            JOIN cliente c ON c.id = a.cliente_id AND c.email IS NOT NULL
            WHERE a.status = 'AGENDADO'
              AND a.inicio > :agora AND a.inicio <= :ate
              AND NOT EXISTS (
                  SELECT 1 FROM notificacao n
                  WHERE n.agendamento_id = a.id
                    AND n.criada_em > a.inicio - (CAST(:ate AS timestamptz) - CAST(:agora AS timestamptz)))
            ORDER BY a.inicio, a.id
            LIMIT 200
            """)
    List<Agendamento> semLembrete(@Param("agora") Instant agora, @Param("ate") Instant ate);
}
