package com.matheus.agendapro.profissional.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.profissional.model.ProfissionalServico;

public interface ProfissionalServicoRepository extends JpaRepository<ProfissionalServico, Long> {

    List<ProfissionalServico> findByEmpresaIdAndProfissionalId(Long empresaId, Long profissionalId);

    List<ProfissionalServico> findByEmpresaIdAndProfissionalIdIn(Long empresaId, Collection<Long> profissionalIds);

    boolean existsByEmpresaIdAndProfissionalIdAndServicoId(Long empresaId, Long profissionalId, Long servicoId);
}
