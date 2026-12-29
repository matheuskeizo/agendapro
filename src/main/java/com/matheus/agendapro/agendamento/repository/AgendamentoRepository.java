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
}
