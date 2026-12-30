package com.matheus.agendapro.integracao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

/** Os números do painel, com agendamentos gravados direto no banco para escolher dia, status e preço. */
class PainelIT extends IntegracaoBase {

    private String admin;
    private Long bia;
    private Long caio;
    private Long corte;
    private Long joana;

    @BeforeEach
    void montarSalao() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        corte = cadastrarServico(admin, "Corte", 60, "80.00");
        bia = cadastrarProfissional(admin, "Bia Lima", null);
        caio = cadastrarProfissional(admin, "Caio Reis", null);
        joana = cadastrarCliente(admin, "Joana Dias", "11987654321", null);
    }

    @Test
    void somaOPeriodoESeparaPorProfissional() throws Exception {
        gravar(bia, "2026-11-10T09:00:00-03:00", "CONCLUIDO", "80.00", false);
        gravar(bia, "2026-11-10T10:00:00-03:00", "CONCLUIDO", "120.50", true);
        gravar(bia, "2026-11-10T11:00:00-03:00", "FALTOU", "80.00", false);
        gravar(caio, "2026-11-11T09:00:00-03:00", "CANCELADO", "60.00", false);
        gravar(caio, "2026-11-11T10:00:00-03:00", "CONCLUIDO", "60.00", false);

        painel(admin, "2026-11-01", "2026-11-30").andExpect(status().isOk())
                .andExpect(jsonPath("$.total.concluidos").value(3))
                .andExpect(jsonPath("$.total.faturado").value(260.5))
                .andExpect(jsonPath("$.total.faltas").value(1))
                .andExpect(jsonPath("$.total.perdidoEmFaltas").value(80.0))
                .andExpect(jsonPath("$.total.cancelados").value(1))
                .andExpect(jsonPath("$.total.recuperados").value(1))
                .andExpect(jsonPath("$.total.valorRecuperado").value(120.5))
                .andExpect(jsonPath("$.profissionais.length()").value(2))
                .andExpect(jsonPath("$.profissionais[0].nome").value("Bia Lima"))
                .andExpect(jsonPath("$.profissionais[0].numeros.faturado").value(200.5))
                .andExpect(jsonPath("$.profissionais[1].numeros.cancelados").value(1));
    }

    @Test
    void oRecuperadoQueDepoisFoiCanceladoOuFaltouNaoConta() throws Exception {
        gravar(bia, "2026-11-10T09:00:00-03:00", "CANCELADO", "80.00", true);
        gravar(bia, "2026-11-10T10:00:00-03:00", "FALTOU", "80.00", true);

        painel(admin, "2026-11-01", "2026-11-30").andExpect(jsonPath("$.total.recuperados").value(0))
                .andExpect(jsonPath("$.total.valorRecuperado").value(0));
    }

    @Test
    void separaOQueAindaVaiAcontecerDoQuePassouSemBaixa() throws Exception {
        gravar(bia, "2020-01-06T09:00:00-03:00", "AGENDADO", "80.00", false);
        gravar(bia, "2099-01-05T09:00:00-03:00", "AGENDADO", "90.00", false);

        painel(admin, "2020-01-01", "2020-01-31").andExpect(jsonPath("$.total.semBaixa").value(1))
                .andExpect(jsonPath("$.total.previstos").value(0));
        painel(admin, "2099-01-01", "2099-01-31").andExpect(jsonPath("$.total.semBaixa").value(0))
                .andExpect(jsonPath("$.total.previstos").value(1))
                .andExpect(jsonPath("$.total.valorPrevisto").value(90.0));
    }

    @Test
    void osDiasSaoOsDaEmpresaENaoOsDeUtc() throws Exception {
        // 22h de 30/11 em Brasília já é 1º de dezembro em UTC
        gravar(bia, "2026-11-30T22:00:00-03:00", "CONCLUIDO", "80.00", false);

        painel(admin, "2026-11-30", "2026-11-30").andExpect(jsonPath("$.total.concluidos").value(1));
        painel(admin, "2026-12-01", "2026-12-01").andExpect(jsonPath("$.total.concluidos").value(0))
                .andExpect(jsonPath("$.total.faturado").value(0))
                .andExpect(jsonPath("$.profissionais.length()").value(0));
    }

    @Test
    void outraEmpresaNaoEntraNaConta() throws Exception {
        gravar(bia, "2026-11-10T09:00:00-03:00", "CONCLUIDO", "80.00", false);
        String outra = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");

        painel(outra, "2026-11-01", "2026-11-30").andExpect(status().isOk())
                .andExpect(jsonPath("$.total.concluidos").value(0))
                .andExpect(jsonPath("$.profissionais.length()").value(0));
    }

    @Test
    void recusaPeriodoInvertidoEQuemNaoEAdmin() throws Exception {
        painel(admin, "2026-11-30", "2026-11-01").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        cadastrarUsuario(admin, "Dani Rocha", "dani@email.com", "RECEPCAO");
        painel(entrar("studio-aurora", "dani@email.com", SENHA_PADRAO), "2026-11-01", "2026-11-30")
                .andExpect(status().isForbidden());
    }

    private ResultActions painel(String token, String de, String ate) throws Exception {
        return mvc.perform(get("/painel?de=" + de + "&ate=" + ate).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private void gravar(Long profissionalId, String inicio, String status, String preco, boolean daEspera) {
        jdbc.update("""
                INSERT INTO agendamento (empresa_id, profissional_id, cliente_id, servico_id, inicio, fim, preco, status,
                                         criado_em, da_espera)
                SELECT empresa_id, id, ?, ?, ?::timestamptz, ?::timestamptz + interval '1 hour', ?, ?, now(), ?
                FROM profissional WHERE id = ?
                """, joana, corte, inicio, inicio, new BigDecimal(preco), status, daEspera, profissionalId);
    }
}
