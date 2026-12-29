package com.matheus.agendapro.agenda.repository;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;

public interface HorarioDeTrabalhoRepository extends JpaRepository<HorarioDeTrabalho, Long> {

    Page<HorarioDeTrabalho> findByEmpresaIdAndProfissionalId(Long empresaId, Long profissionalId, Pageable pageable);

    Optional<HorarioDeTrabalho> findByIdAndProfissionalIdAndEmpresaId(Long id, Long profissionalId, Long empresaId);

    /**
     * Há algum intervalo do profissional, no mesmo dia, que se sobreponha a [inicio, fim)? Dois intervalos se
     * sobrepõem quando o início de um vem antes do fim do outro e vice-versa. Encostar (12:00 e 12:00) não conta.
     */
    boolean existsByEmpresaIdAndProfissionalIdAndDiaDaSemanaAndHoraInicioLessThanAndHoraFimGreaterThan(
            Long empresaId, Long profissionalId, short diaDaSemana, LocalTime fim, LocalTime inicio);

    List<HorarioDeTrabalho> findByEmpresaIdAndProfissionalIdAndDiaDaSemanaOrderByHoraInicio(
            Long empresaId, Long profissionalId, short diaDaSemana);
}
