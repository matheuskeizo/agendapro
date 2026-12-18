package com.matheus.agendapro.agenda.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.agenda.model.Bloqueio;

public interface BloqueioRepository extends JpaRepository<Bloqueio, Long> {

    Page<Bloqueio> findByEmpresaIdAndProfissionalId(Long empresaId, Long profissionalId, Pageable pageable);

    Optional<Bloqueio> findByIdAndProfissionalIdAndEmpresaId(Long id, Long profissionalId, Long empresaId);
}
