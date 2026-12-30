package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

@TestPropertySource(properties = "agendapro.demonstracao.ativa=true")
class DemonstracaoIT extends IntegracaoBase {

    private final LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Test
    void cadaVisitaGanhaUmSalaoCheioComUmAcessoPorPapel() throws Exception {
        Map<String, String> acessos = criar();

        assertThat(acessos).containsOnlyKeys("ADMIN", "RECEPCAO", "PROFISSIONAL", "CLIENTE");
        for (Map.Entry<String, String> acesso : acessos.entrySet()) {
            ver("/me", acesso.getValue()).andExpect(status().isOk()).andExpect(jsonPath("$.papel").value(acesso.getKey()));
        }
        // qualquer dia da semana em que o visitante chegue, a agenda de hoje tem gente
        ver("/agendamentos?de=%s&ate=%s".formatted(hoje, hoje), acessos.get("ADMIN"))
                .andExpect(jsonPath("$.totalElementos").value(greaterThan(8)));
        ver("/agendamentos?de=%s&ate=%s".formatted(hoje, hoje.plusDays(6)), acessos.get("PROFISSIONAL"))
                .andExpect(jsonPath("$.totalElementos").value(greaterThan(5)));
        ver("/agendamentos?de=%s&ate=%s".formatted(hoje.plusDays(1), hoje.plusDays(9)), acessos.get("CLIENTE"))
                .andExpect(jsonPath("$.totalElementos").value(greaterThan(0)));
        ver("/espera", acessos.get("CLIENTE")).andExpect(jsonPath("$.length()").value(1));
        ver("/auditoria", acessos.get("ADMIN")).andExpect(jsonPath("$.totalElementos").value(greaterThan(10)));
        ver("/painel?de=%s&ate=%s".formatted(hoje.minusDays(30), hoje), acessos.get("ADMIN"))
                .andExpect(jsonPath("$.total.faturado").value(greaterThan(1000.0)))
                .andExpect(jsonPath("$.total.faltas").value(greaterThan(0)))
                .andExpect(jsonPath("$.total.recuperados").value(greaterThan(0)));
    }

    @Test
    void osDadosRespeitamAsRegrasDaAgenda() throws Exception {
        criar();

        // atendimentos fora do expediente do profissional
        assertThat(contar("""
                SELECT count(*) FROM agendamento a WHERE NOT EXISTS (
                    SELECT 1 FROM horario_de_trabalho h WHERE h.profissional_id = a.profissional_id
                      AND h.dia_da_semana = extract(isodow FROM a.inicio AT TIME ZONE 'America/Sao_Paulo')
                      AND h.hora_inicio <= (a.inicio AT TIME ZONE 'America/Sao_Paulo')::time
                      AND h.hora_fim >= (a.fim AT TIME ZONE 'America/Sao_Paulo')::time)
                """)).isZero();
        // serviço que o profissional não faz
        assertThat(contar("""
                SELECT count(*) FROM agendamento a WHERE NOT EXISTS (SELECT 1 FROM profissional_servico ps
                    WHERE ps.profissional_id = a.profissional_id AND ps.servico_id = a.servico_id)
                """)).isZero();
        assertThat(contar("""
                SELECT count(*) FROM agendamento a JOIN bloqueio b ON b.profissional_id = a.profissional_id
                 AND a.inicio < b.fim AND b.inicio < a.fim WHERE a.status <> 'CANCELADO'
                """)).isZero();
        assertThat(contar("SELECT count(*) FROM agendamento WHERE status IN ('CONCLUIDO', 'FALTOU') AND inicio > now()"))
                .isZero();
        assertThat(contar("SELECT count(*) FROM agendamento WHERE status = 'AGENDADO' AND inicio > now()")).isPositive();
        // a mesma cliente em dois lugares ao mesmo tempo
        assertThat(contar("""
                SELECT count(*) FROM agendamento a JOIN agendamento b ON a.id < b.id AND a.cliente_id = b.cliente_id
                 AND a.inicio < b.fim AND b.inicio < a.fim
                """)).isZero();
    }

    @Test
    void umVisitanteNaoVeOSalaoDoOutro() throws Exception {
        String primeiro = criar().get("ADMIN");
        criar();

        assertThat(contar("SELECT count(*) FROM empresa")).isEqualTo(2);
        ver("/profissionais", primeiro).andExpect(jsonPath("$.totalElementos").value(4));
    }

    private Map<String, String> criar() throws Exception {
        return JsonPath.read(mvc.perform(post("/demonstracao")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.acessos");
    }

    private ResultActions ver(String rota, String token) throws Exception {
        return mvc.perform(get(rota).header(HttpHeaders.AUTHORIZATION, bearer(token))).andExpect(status().isOk());
    }
}
