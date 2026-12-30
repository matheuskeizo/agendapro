package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * A rede de segurança do isolamento: pega da própria aplicação todas as rotas com id e tenta cada uma com o
 * id de outra empresa. Uma rota nova que não entrar na lista quebra o teste.
 */
class TodaRotaComIdIT extends IntegracaoBase {

    private record Pedido(String url, String corpo) {
    }

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping rotas;

    @Test
    void todaRotaComIdResponde404ParaOutraEmpresa() throws Exception {
        String adminA = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long usuario = cadastrarUsuario(adminA, "Bia", "bia@email.com", "PROFISSIONAL");
        Long servico = cadastrarServico(adminA, "Corte", 30, "40");
        Long profissional = cadastrarProfissional(adminA, "Bia", usuario);
        vincularServicos(adminA, profissional, servico);
        Long horario = cadastrarHorario(adminA, profissional, 1, "09:00", "12:00");
        Long bloqueio = cadastrarBloqueio(adminA, profissional, "2099-01-05T09:00:00-03:00", "2099-01-05T10:00:00-03:00");
        Long cliente = autocadastrarCliente("studio-aurora", "Joana", "11987654321", "joana@email.com");
        Long agendamento = agendar(adminA, profissional, servico, cliente, naSegunda("09:00"));
        String dia = naSegunda("09:00").substring(0, 10);
        Long espera = jdbc.queryForObject("INSERT INTO espera (empresa_id, cliente_id, profissional_id, servico_id, dia, criada_em) "
                + "SELECT empresa_id, id, ?, ?, ?::date, now() FROM cliente WHERE id = ? RETURNING id",
                Long.class, profissional, servico, dia, cliente);

        String adminB = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        autocadastrarCliente("studio-luna", "Nina", "11987654321", "nina@email.com");
        String clienteB = entrar("studio-luna", "nina@email.com", SENHA_PADRAO);

        String daAgenda = "/profissionais/" + profissional;
        String doAgendamento = "/agendamentos/" + agendamento;
        Map<String, Pedido> pedidos = new HashMap<>();
        pedidos.put("GET /servicos/{id}", new Pedido("/servicos/" + servico, null));
        pedidos.put("PUT /servicos/{id}", new Pedido("/servicos/" + servico, "{\"nome\":\"X\",\"duracaoMinutos\":30,\"preco\":1}"));
        pedidos.put("GET /profissionais/{id}", new Pedido(daAgenda, null));
        pedidos.put("PUT /profissionais/{id}", new Pedido(daAgenda, "{\"nome\":\"X\"}"));
        pedidos.put("PUT /profissionais/{id}/servicos", new Pedido(daAgenda + "/servicos", "{\"servicoIds\":[]}"));
        pedidos.put("GET /profissionais/{profissionalId}/horarios", new Pedido(daAgenda + "/horarios", null));
        pedidos.put("POST /profissionais/{profissionalId}/horarios",
                new Pedido(daAgenda + "/horarios", corpoDeHorario(2, "09:00", "12:00")));
        pedidos.put("DELETE /profissionais/{profissionalId}/horarios/{horarioId}",
                new Pedido(daAgenda + "/horarios/" + horario, null));
        pedidos.put("GET /profissionais/{profissionalId}/bloqueios", new Pedido(daAgenda + "/bloqueios", null));
        pedidos.put("POST /profissionais/{profissionalId}/bloqueios", new Pedido(daAgenda + "/bloqueios",
                corpoDeBloqueio("2099-01-06T09:00:00-03:00", "2099-01-06T10:00:00-03:00", "x")));
        pedidos.put("DELETE /profissionais/{profissionalId}/bloqueios/{bloqueioId}",
                new Pedido(daAgenda + "/bloqueios/" + bloqueio, null));
        pedidos.put("GET /profissionais/{profissionalId}/horarios-livres",
                new Pedido(daAgenda + "/horarios-livres?servicoId=" + servico + "&dia=" + dia, null));
        pedidos.put("GET /clientes/{id}", new Pedido("/clientes/" + cliente, null));
        pedidos.put("PUT /clientes/{id}", new Pedido("/clientes/" + cliente, "{\"nome\":\"X\",\"telefone\":\"11900000000\"}"));
        pedidos.put("POST /usuarios/{id}/desativar", new Pedido("/usuarios/" + usuario + "/desativar", null));
        pedidos.put("POST /usuarios/{id}/ativar", new Pedido("/usuarios/" + usuario + "/ativar", null));
        pedidos.put("GET /agendamentos/{id}", new Pedido(doAgendamento, null));
        for (String acao : new String[] {"cancelar", "concluir", "faltou"}) {
            pedidos.put("POST /agendamentos/{id}/" + acao, new Pedido(doAgendamento + "/" + acao, null));
        }
        pedidos.put("POST /agendamentos/{id}/remarcar",
                new Pedido(doAgendamento + "/remarcar", "{\"inicio\":\"" + naSegunda("10:00") + "\"}"));
        pedidos.put("DELETE /espera/{id}", new Pedido("/espera/" + espera, null));

        assertThat(pedidos.keySet()).as("toda rota com id precisa estar aqui").isEqualTo(rotasComId());

        String antes = retrato();
        for (Map.Entry<String, Pedido> rota : pedidos.entrySet()) {
            String metodo = rota.getKey().split(" ")[0];
            // a lista de espera é a única que só o cliente usa
            String token = rota.getKey().contains("/espera") ? clienteB : adminB;
            var pedido = request(HttpMethod.valueOf(metodo), rota.getValue().url())
                    .header(HttpHeaders.AUTHORIZATION, bearer(token));
            if (rota.getValue().corpo() != null) {
                pedido.contentType(MediaType.APPLICATION_JSON).content(rota.getValue().corpo());
            }
            assertThat(mvc.perform(pedido).andReturn().getResponse().getStatus()).as(rota.getKey()).isEqualTo(404);
        }
        assertThat(retrato()).as("nada da outra empresa pode ter mudado").isEqualTo(antes);
    }

    @Test
    void asListasSemIdSoTrazemOQueEDaPropriaEmpresa() throws Exception {
        String adminA = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long servico = cadastrarServico(adminA, "Corte", 30, "40");
        Long profissional = cadastrarProfissional(adminA, "Bia", null);
        Long joana = autocadastrarCliente("studio-aurora", "Joana", "11987654321", "joana@email.com");
        jdbc.update("INSERT INTO espera (empresa_id, cliente_id, profissional_id, servico_id, dia, criada_em) "
                + "SELECT empresa_id, id, ?, ?, '2099-01-05', now() FROM cliente WHERE id = ?", profissional, servico, joana);
        String adminB = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        autocadastrarCliente("studio-luna", "Nina", "11987654321", "nina@email.com");
        String clienteB = entrar("studio-luna", "nina@email.com", SENHA_PADRAO);

        mvc.perform(get("/auditoria").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get("/auditoria").header(HttpHeaders.AUTHORIZATION, bearer(adminA)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElementos").value(2));
        mvc.perform(get("/espera").header(HttpHeaders.AUTHORIZATION, bearer(clienteB)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/clientes/nomes").param("busca", "joana").header(HttpHeaders.AUTHORIZATION, bearer(adminB)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    private Set<String> rotasComId() {
        return rotas.getHandlerMethods().keySet().stream()
                .flatMap(rota -> rota.getPatternValues().stream().filter(caminho -> caminho.contains("{"))
                        .flatMap(caminho -> rota.getMethodsCondition().getMethods().stream()
                                .map(metodo -> metodo + " " + caminho)))
                .collect(Collectors.toSet());
    }

    /** O conteúdo das tabelas da empresa A em texto, para comparar antes e depois. */
    private String retrato() {
        StringBuilder tudo = new StringBuilder();
        for (String tabela : new String[] {"usuario", "servico", "profissional", "profissional_servico",
                "horario_de_trabalho", "bloqueio", "cliente", "agendamento", "espera"}) {
            tudo.append(jdbc.queryForObject("SELECT coalesce(string_agg(t::text, ';' ORDER BY t::text), '') FROM " + tabela
                    + " t WHERE empresa_id = (SELECT id FROM empresa WHERE codigo = 'studio-aurora')", String.class));
        }
        return tudo.toString();
    }
}
