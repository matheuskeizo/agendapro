package com.matheus.agendapro.profissional.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.matheus.agendapro.profissional.model.Profissional;

import jakarta.persistence.LockModeType;

/** Todo método recebe o empresaId: nenhuma consulta olha profissionais de outra empresa. */
public interface ProfissionalRepository extends JpaRepository<Profissional, Long> {

    Optional<Profissional> findByIdAndEmpresaId(Long id, Long empresaId);

    Optional<Profissional> findByUsuarioIdAndEmpresaId(Long usuarioId, Long empresaId);

    Page<Profissional> findByEmpresaId(Long empresaId, Pageable pageable);

    Page<Profissional> findByEmpresaIdAndAtivo(Long empresaId, boolean ativo, Pageable pageable);

    List<Profissional> findByEmpresaIdAndIdIn(Long empresaId, Collection<Long> ids);

    /**
     * Trava compartilhada, até o fim da transação: vários agendamentos seguem juntos, mas nenhum bloqueio
     * entra no meio (ele pede a trava exclusiva). Entre dois agendamentos quem decide é a exclusão do banco.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select p from Profissional p where p.id = :id and p.empresaId = :empresaId")
    Optional<Profissional> travarParaAgendar(@Param("id") Long id, @Param("empresaId") Long empresaId);

    /** Trava exclusiva: espera os agendamentos em andamento terminarem e segura os próximos. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Profissional p where p.id = :id and p.empresaId = :empresaId")
    Optional<Profissional> travarParaBloquear(@Param("id") Long id, @Param("empresaId") Long empresaId);
}
