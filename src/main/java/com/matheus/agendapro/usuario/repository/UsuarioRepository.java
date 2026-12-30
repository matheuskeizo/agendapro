package com.matheus.agendapro.usuario.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;

/**
 * Todo método recebe o empresaId. A empresa vem do token da requisição e nunca do corpo ou da URL,
 * e nenhuma consulta olha usuários de outra empresa.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmpresaIdAndEmail(Long empresaId, String email);

    Optional<Usuario> findByIdAndEmpresaId(Long id, Long empresaId);

    boolean existsByEmpresaIdAndEmail(Long empresaId, String email);

    Page<Usuario> findByEmpresaId(Long empresaId, Pageable pageable);

    Page<Usuario> findByEmpresaIdAndPapel(Long empresaId, Papel papel, Pageable pageable);
}
