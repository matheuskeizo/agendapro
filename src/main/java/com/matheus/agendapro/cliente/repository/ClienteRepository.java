package com.matheus.agendapro.cliente.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.cliente.model.Cliente;

/** Todo método recebe o empresaId: nenhuma consulta olha clientes de outra empresa. */
public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByIdAndEmpresaId(Long id, Long empresaId);

    Optional<Cliente> findByUsuarioIdAndEmpresaId(Long usuarioId, Long empresaId);

    Page<Cliente> findByEmpresaId(Long empresaId, Pageable pageable);

    Page<Cliente> findByEmpresaIdAndAtivo(Long empresaId, boolean ativo, Pageable pageable);

    // o Spring Data escapa % e _ no "Containing": quem digita "%" procura um "%" de verdade
    Page<Cliente> findByEmpresaIdAndNomeContainingIgnoreCase(Long empresaId, String nome, Pageable pageable);

    Page<Cliente> findByEmpresaIdAndAtivoAndNomeContainingIgnoreCase(
            Long empresaId, boolean ativo, String nome, Pageable pageable);

    boolean existsByEmpresaIdAndEmail(Long empresaId, String email);

    boolean existsByEmpresaIdAndEmailAndIdNot(Long empresaId, String email, Long id);

    List<Cliente> findByEmpresaIdAndIdIn(Long empresaId, Collection<Long> ids);
}
