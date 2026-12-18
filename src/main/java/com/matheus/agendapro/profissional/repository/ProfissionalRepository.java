package com.matheus.agendapro.profissional.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.profissional.model.Profissional;

/** Todo método recebe o empresaId: nenhuma consulta olha profissionais de outra empresa. */
public interface ProfissionalRepository extends JpaRepository<Profissional, Long> {

    Optional<Profissional> findByIdAndEmpresaId(Long id, Long empresaId);

    Optional<Profissional> findByUsuarioIdAndEmpresaId(Long usuarioId, Long empresaId);

    Page<Profissional> findByEmpresaId(Long empresaId, Pageable pageable);

    Page<Profissional> findByEmpresaIdAndAtivo(Long empresaId, boolean ativo, Pageable pageable);
}
