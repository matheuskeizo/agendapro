package com.matheus.agendapro.agenda.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.matheus.agendapro.agenda.model.Bloqueio;

public interface BloqueioRepository extends JpaRepository<Bloqueio, Long> {

    Page<Bloqueio> findByEmpresaIdAndProfissionalId(Long empresaId, Long profissionalId, Pageable pageable);

    Optional<Bloqueio> findByIdAndProfissionalIdAndEmpresaId(Long id, Long profissionalId, Long empresaId);

    /** Os bloqueios que cruzam [de, ate). A ordem dos parâmetros segue o nome: primeiro o fim da janela. */
    List<Bloqueio> findByEmpresaIdAndProfissionalIdAndInicioLessThanAndFimGreaterThan(
            Long empresaId, Long profissionalId, Instant ate, Instant de);

    Page<Bloqueio> findByEmpresaIdAndProfissionalIdAndInicioLessThanAndFimGreaterThan(
            Long empresaId, Long profissionalId, Instant ate, Instant de, Pageable pageable);

    /** Os que cruzam [de, ate). profissionalId nulo traz a equipe inteira. */
    @Query("""
            select b from Bloqueio b
            where b.empresaId = :empresaId and (:profissionalId is null or b.profissionalId = :profissionalId)
              and b.inicio < :ate and b.fim > :de
            order by b.inicio, b.id
            """)
    List<Bloqueio> daAgenda(
            @Param("empresaId") Long empresaId, @Param("profissionalId") Long profissionalId,
            @Param("de") Instant de, @Param("ate") Instant ate);
}
