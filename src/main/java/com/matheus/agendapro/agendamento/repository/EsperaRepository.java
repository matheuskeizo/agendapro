package com.matheus.agendapro.agendamento.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.agendamento.model.Espera;

/** Todo método recebe o empresaId: nenhuma consulta olha a espera de outra empresa. */
public interface EsperaRepository extends JpaRepository<Espera, Long> {

    List<Espera> findByEmpresaIdAndProfissionalIdAndDiaOrderById(Long empresaId, Long profissionalId, LocalDate dia);

    List<Espera> findByEmpresaIdAndClienteIdAndDiaGreaterThanEqualOrderByDiaAscIdAsc(
            Long empresaId, Long clienteId, LocalDate dia);

    Optional<Espera> findByIdAndEmpresaIdAndClienteId(Long id, Long empresaId, Long clienteId);

    Optional<Espera> findByEmpresaIdAndClienteIdAndProfissionalIdAndServicoIdAndDia(
            Long empresaId, Long clienteId, Long profissionalId, Long servicoId, LocalDate dia);
}
