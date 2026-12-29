package com.matheus.agendapro.agendamento.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.matheus.agendapro.agenda.model.HorarioDeTrabalho;

class GradeDeHorariosTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate SEGUNDA = LocalDate.of(2027, 1, 4);

    @Test
    void deveOferecerIniciosDe15Em15MinutosEnquantoOServicoCabe() {
        assertThat(horas(30, expediente("09:00", "10:00"))).containsExactly("09:00", "09:15", "09:30");
    }

    @Test
    void deveContarAGradeAPartirDoInicioDoExpediente() {
        assertThat(horas(30, expediente("09:10", "10:00"))).containsExactly("09:10", "09:25");
    }

    @Test
    void naoDeveAtravessarDoisExpedientesMesmoQueEncostem() {
        assertThat(horas(60, expediente("09:00", "12:00"), expediente("12:00", "14:00")))
                .contains("11:00", "12:00")
                .doesNotContain("11:15", "11:30", "11:45");
    }

    @Test
    void naoDeveOferecerNadaSeOServicoNaoCabeOuNaoHaExpediente() {
        assertThat(horas(90, expediente("09:00", "10:00"))).isEmpty();
        assertThat(horas(30)).isEmpty();
    }

    @Test
    void deveUsarODiaEAHoraDaEmpresaMesmoQuandoEmUtcJaEODiaSeguinte() {
        assertThat(GradeDeHorarios.inicios(
                SEGUNDA, SAO_PAULO, List.of(expediente("21:30", "22:00")), Duration.ofMinutes(30)))
                .containsExactly(Instant.parse("2027-01-05T00:30:00Z"));
    }

    private static List<String> horas(int duracao, HorarioDeTrabalho... expedientes) {
        return GradeDeHorarios.inicios(SEGUNDA, SAO_PAULO, List.of(expedientes), Duration.ofMinutes(duracao)).stream()
                .map(instante -> instante.atZone(SAO_PAULO).toLocalTime().toString())
                .toList();
    }

    private static HorarioDeTrabalho expediente(String inicio, String fim) {
        return new HorarioDeTrabalho(3L, 10L, 1, LocalTime.parse(inicio), LocalTime.parse(fim));
    }
}
