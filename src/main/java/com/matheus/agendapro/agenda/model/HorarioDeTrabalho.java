package com.matheus.agendapro.agenda.model;

import java.time.LocalTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Um intervalo em que o profissional atende num dia da semana, na hora local da empresa.
 * O dia segue a ISO (1 = segunda, 7 = domingo), o mesmo número de {@link java.time.DayOfWeek#getValue()}.
 */
@Entity
@Table(name = "horario_de_trabalho")
public class HorarioDeTrabalho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false)
    private Long empresaId;

    @Column(name = "profissional_id", nullable = false)
    private Long profissionalId;

    @Column(name = "dia_da_semana", nullable = false)
    private short diaDaSemana;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime horaInicio;

    @Column(name = "hora_fim", nullable = false)
    private LocalTime horaFim;

    protected HorarioDeTrabalho() {
    }

    public HorarioDeTrabalho(
            Long empresaId, Long profissionalId, int diaDaSemana, LocalTime horaInicio, LocalTime horaFim) {
        this.empresaId = empresaId;
        this.profissionalId = profissionalId;
        this.diaDaSemana = (short) diaDaSemana;
        this.horaInicio = horaInicio;
        this.horaFim = horaFim;
    }

    public Long getId() {
        return id;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    public Long getProfissionalId() {
        return profissionalId;
    }

    public short getDiaDaSemana() {
        return diaDaSemana;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFim() {
        return horaFim;
    }
}
