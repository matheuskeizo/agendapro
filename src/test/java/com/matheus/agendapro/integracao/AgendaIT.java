package com.matheus.agendapro.integracao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

/** Expediente e bloqueios da equipe inteira numa requisição só, para desenhar a agenda. */
class AgendaIT extends IntegracaoBase {

    private String admin;
    private Long bia;
    private Long caio;

    @BeforeEach
    void preparar() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        bia = cadastrarProfissional(admin, "Bia Lima", cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL"));
        caio = cadastrarProfissional(admin, "Caio Reis", null);
        cadastrarHorario(admin, bia, 1, "09:00", "12:00");
        cadastrarHorario(admin, caio, 2, "10:00", "18:00");
        cadastrarBloqueio(admin, caio, "2099-01-05T22:00:00-03:00", "2099-01-05T23:00:00-03:00");
    }

    @Test
    void trazAEquipeInteiraParaAdminERecepcao() throws Exception {
        cadastrarUsuario(admin, "Dani Rocha", "dani@email.com", "RECEPCAO");
        String recepcao = entrar("studio-aurora", "dani@email.com", SENHA_PADRAO);

        for (String token : new String[] {admin, recepcao}) {
            agenda(token, "2099-01-05", "2099-01-11").andExpect(status().isOk())
                    .andExpect(jsonPath("$.expedientes.length()").value(2))
                    .andExpect(jsonPath("$.expedientes[0].profissionalId").value(bia))
                    .andExpect(jsonPath("$.expedientes[0].horaInicio").value("09:00"))
                    .andExpect(jsonPath("$.bloqueios.length()").value(1))
                    .andExpect(jsonPath("$.bloqueios[0].profissionalId").value(caio));
        }
    }

    @Test
    void oProfissionalSoRecebeAPropriaAgenda() throws Exception {
        agenda(entrar("studio-aurora", "bia@email.com", SENHA_PADRAO), "2099-01-05", "2099-01-11")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expedientes.length()").value(1))
                .andExpect(jsonPath("$.expedientes[0].profissionalId").value(bia))
                .andExpect(jsonPath("$.bloqueios.length()").value(0));
    }

    @Test
    void oProfissionalSemAgendaLigadaNaoRecebeADosColegas() throws Exception {
        cadastrarUsuario(admin, "Nina Paz", "nina@email.com", "PROFISSIONAL");

        agenda(entrar("studio-aurora", "nina@email.com", SENHA_PADRAO), "2099-01-05", "2099-01-11")
                .andExpect(status().isForbidden());
    }

    @Test
    void osDiasSaoOsDaEmpresa() throws Exception {
        // 22h do dia 5 em Brasília já é dia 6 em UTC
        agenda(admin, "2099-01-05", "2099-01-05").andExpect(jsonPath("$.bloqueios.length()").value(1));
        agenda(admin, "2099-01-06", "2099-01-06").andExpect(jsonPath("$.bloqueios.length()").value(0));
    }

    @Test
    void outraEmpresaNaoAparece() throws Exception {
        agenda(cadastrarEmpresaEEntrar("studio-luna", "lia@email.com"), "2099-01-05", "2099-01-11")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expedientes.length()").value(0))
                .andExpect(jsonPath("$.bloqueios.length()").value(0));
    }

    @Test
    void recusaPeriodoInvertidoOuLongoDemais() throws Exception {
        agenda(admin, "2099-01-06", "2099-01-05").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        agenda(admin, "2099-01-01", "2099-02-01").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    private ResultActions agenda(String token, String de, String ate) throws Exception {
        return mvc.perform(get("/agenda?de=" + de + "&ate=" + ate).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }
}
