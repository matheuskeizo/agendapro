package com.matheus.agendapro.servico.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.servico.model.Servico;

/** Todo método recebe o empresaId: nenhuma consulta olha serviços de outra empresa. */
public interface ServicoRepository extends JpaRepository<Servico, Long> {

    Optional<Servico> findByIdAndEmpresaId(Long id, Long empresaId);

    Page<Servico> findByEmpresaId(Long empresaId, Pageable pageable);

    Page<Servico> findByEmpresaIdAndAtivo(Long empresaId, boolean ativo, Pageable pageable);

    List<Servico> findByEmpresaIdAndIdIn(Long empresaId, Collection<Long> ids);

    boolean existsByEmpresaIdAndNomeIgnoreCase(Long empresaId, String nome);

    boolean existsByEmpresaIdAndNomeIgnoreCaseAndIdNot(Long empresaId, String nome, Long id);
}
