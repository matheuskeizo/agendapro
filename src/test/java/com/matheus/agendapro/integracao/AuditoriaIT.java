package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class AuditoriaIT extends IntegracaoBase {

    private String admin;
    private Long corte;
    private Long bia;

    @BeforeEach
    void montarSalao() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        corte = cadastrarServico(admin, "Corte", 30, "80");
        bia = cadastrarProfissional(admin, "Bia Lima", null);
    }

    @Test
    void osCadastrosContamOQueMudou() throws Exception {
        vincularServicos(admin, bia, corte);
        Long horario = cadastrarHorario(admin, bia, 1, "09:00", "12:00");
        Long bloqueio = cadastrarBloqueio(admin, bia, "2099-01-05T09:00:00-03:00", "2099-01-05T10:00:00-03:00");
        Long joana = cadastrarCliente(admin, "Joana Dias", "11987654321", null);
        Long caio = cadastrarUsuario(admin, "Caio Reis", "caio@email.com", "RECEPCAO");
        alterar("/servicos/" + corte, "{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":90,\"ativo\":false}");
        alterar("/profissionais/" + bia, "{\"nome\":\"Bia L.\"}");
        alterar("/clientes/" + joana, "{\"nome\":\"Joana Dias\",\"telefone\":\"11900000000\"}");
        for (String rota : new String[] {"horarios/" + horario, "bloqueios/" + bloqueio}) {
            mvc.perform(delete("/profissionais/" + bia + "/" + rota).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                    .andExpect(status().isNoContent());
        }
        for (String acao : new String[] {"desativar", "ativar"}) {
            mvc.perform(post("/usuarios/" + caio + "/" + acao).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                    .andExpect(status().isOk());
        }

        assertThat(historico()).containsExactly(
                "Cadastrou o serviço Corte (30 min, R$ 80,00)",
                "Cadastrou o profissional Bia Lima",
                "Definiu os serviços de Bia Lima: Corte",
                "Adicionou expediente de Bia Lima: segunda-feira, 09:00 às 12:00",
                "Bloqueou a agenda de Bia Lima de 05/01/2099 09:00 a 05/01/2099 10:00",
                "Cadastrou o cliente Joana Dias",
                "Criou o login de Caio Reis (recepção)",
                "Alterou o serviço Corte: preço de R$ 80,00 para R$ 90,00, desativado",
                "Alterou o profissional Bia L.: nome (era Bia Lima)",
                // o número não entra: o histórico não pode virar uma segunda cópia dos dados pessoais
                "Alterou o cliente Joana Dias: telefone",
                "Removeu expediente de Bia L.: segunda-feira, 09:00 às 12:00",
                "Removeu o bloqueio de Bia L. de 05/01/2099 09:00 a 05/01/2099 10:00",
                "Tirou o acesso de Caio Reis",
                "Devolveu o acesso de Caio Reis");
    }

    @Test
    void salvarSemMudarNadaNaoEncheOHistorico() throws Exception {
        alterar("/servicos/" + corte, "{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":80.00,\"ativo\":true}");
        alterar("/profissionais/" + bia, "{\"nome\":\"Bia Lima\"}");
        alterar("/profissionais/" + bia + "/servicos", "{\"servicoIds\":[]}");

        assertThat(historico()).hasSize(2);
    }

    @Test
    void osHorariosDizemQuemMexeu() throws Exception {
        vincularServicos(admin, bia, corte);
        cadastrarHorario(admin, bia, 1, "09:00", "12:00");
        autocadastrarCliente("studio-aurora", "Joana Dias", "11987654321", "joana@email.com");
        String joana = entrar("studio-aurora", "joana@email.com", SENHA_PADRAO);
        Long marcado = agendar(joana, bia, corte, null, naSegunda("09:00"));
        mvc.perform(post("/agendamentos/" + marcado + "/remarcar").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"inicio\":\"" + naSegunda("10:00") + "\"}"))
                .andExpect(status().isOk());
        jdbc.update("UPDATE agendamento SET inicio = inicio - interval '14 days', fim = fim - interval '14 days'");
        mvc.perform(post("/agendamentos/" + marcado + "/faltou").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());

        String dia = naSegunda("09:00").replaceAll("(\\d+)-(\\d+)-(\\d+)T.*", "$3/$2/$1");
        mvc.perform(get("/auditoria").param("busca", "JOANA").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                // do mais novo para o mais antigo
                .andExpect(jsonPath("$.conteudo[1].quem").value("Dona studio-aurora"))
                .andExpect(jsonPath("$.conteudo[1].descricao").value(
                        "Remarcou Corte de Joana Dias com Bia Lima, de %s 09:00 para %s 10:00".formatted(dia, dia)))
                .andExpect(jsonPath("$.conteudo[2].quem").value("Joana Dias"))
                .andExpect(jsonPath("$.conteudo[2].descricao").value(
                        "Marcou Corte de Joana Dias com Bia Lima em %s 09:00".formatted(dia)));
        assertThat(historico().getLast()).startsWith("Registrou falta em Corte de Joana Dias com Bia Lima em ");
    }

    @Test
    void oQueFoiRecusadoNaoEntra() throws Exception {
        mvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"corte\",\"duracaoMinutos\":30,\"preco\":1}"))
                .andExpect(status().isConflict());

        assertThat(historico()).hasSize(2);
    }

    @Test
    void ninguemReescreveOHistoricoNemPeloBanco() {
        assertThatThrownBy(() -> jdbc.update("UPDATE auditoria SET descricao = 'nada aconteceu'"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("DELETE FROM auditoria")).isInstanceOf(DataAccessException.class);
        assertThat(historico()).hasSize(2);
    }

    @Test
    void soOAdminLe() throws Exception {
        cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        String recepcao = entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);

        mvc.perform(get("/auditoria").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isForbidden());
    }

    private List<String> historico() {
        return jdbc.queryForList("SELECT descricao FROM auditoria ORDER BY id", String.class);
    }

    private void alterar(String rota, String corpo) throws Exception {
        mvc.perform(put(rota).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isOk());
    }
}
