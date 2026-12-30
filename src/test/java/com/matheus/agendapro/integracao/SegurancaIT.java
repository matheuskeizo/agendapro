package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/** Sessão que cai na hora, troca de senha e limite de tentativas. */
class SegurancaIT extends IntegracaoBase {

    // ---------- sessão ----------

    @Test
    void quemPerdeOAcessoCaiNaRequisicaoSeguinteEOTokenAntigoNaoVoltaAValer() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long caio = cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        String token = entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);
        ver("/clientes", token).andExpect(status().isOk());

        mvc.perform(post("/usuarios/" + caio + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());
        ver("/clientes", token).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));

        mvc.perform(post("/usuarios/" + caio + "/ativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());
        ver("/clientes", token).andExpect(status().isUnauthorized());
        ver("/clientes", entrar("studio-aurora", "caio@email.com", SENHA_PADRAO)).andExpect(status().isOk());
    }

    @Test
    void desativarAFichaDerrubaOClienteLogado() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long joana = autocadastrarCliente("studio-aurora", "Joana", "11987654321", "joana@email.com");
        String token = entrar("studio-aurora", "joana@email.com", SENHA_PADRAO);

        mvc.perform(put("/clientes/" + joana).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nome":"Joana","telefone":"11987654321","email":"joana@email.com","ativo":false}
                                """))
                .andExpect(status().isOk());

        ver("/clientes/me", token).andExpect(status().isUnauthorized());
    }

    // ---------- senha ----------

    @Test
    void trocarASenhaDerrubaAsOutrasSessoesEDevolveUmaNova() throws Exception {
        String esteAparelho = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        String outroAparelho = entrar("studio-aurora", "ana@email.com", SENHA_PADRAO);

        String resposta = trocarSenha(esteAparelho, SENHA_PADRAO, "senha-nova-456").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        ver("/me", JsonPath.read(resposta, "$.token")).andExpect(status().isOk());
        ver("/me", esteAparelho).andExpect(status().isUnauthorized());
        ver("/me", outroAparelho).andExpect(status().isUnauthorized());
        login("ana@email.com", SENHA_PADRAO).andExpect(status().isUnauthorized());
        entrar("studio-aurora", "ana@email.com", "senha-nova-456");
    }

    @Test
    void senhaAtualErradaNaoTrocaNadaENaoDerrubaASessao() throws Exception {
        String token = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        trocarSenha(token, "chute-errado", "senha-nova-456").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        trocarSenha(token, SENHA_PADRAO, "curta").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));

        ver("/me", token).andExpect(status().isOk());
        entrar("studio-aurora", "ana@email.com", SENHA_PADRAO);
    }

    @Test
    void quemRoubouOTokenNaoTestaSenhasSemLimite() throws Exception {
        String token = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        for (int i = 0; i < 10; i++) {
            trocarSenha(token, "chute-errado", "senha-nova-456").andExpect(status().isBadRequest());
        }
        trocarSenha(token, SENHA_PADRAO, "senha-nova-456").andExpect(status().isTooManyRequests());
    }

    // ---------- limite de tentativas ----------

    @Test
    void depoisDeDezErrosAContaEsperaMesmoComASenhaCerta() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");
        cadastrarEmpresa("studio-luna", "ana@email.com");

        for (int i = 0; i < 10; i++) {
            login("ana@email.com", "errada-" + i).andExpect(status().isUnauthorized());
        }
        // mudar a caixa das letras não abre uma contagem nova
        login(" ANA@email.com ", SENHA_PADRAO).andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.codigo").value("MUITAS_TENTATIVAS"));
        // a mesma pessoa em outra empresa não é afetada
        entrar("studio-luna", "ana@email.com", SENHA_PADRAO);

        jdbc.update("UPDATE tentativa SET expira_em = now() - interval '1 second'");
        entrar("studio-aurora", "ana@email.com", SENHA_PADRAO);
    }

    @Test
    void contaQueNaoExisteRecebeOMesmoLimite() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        for (int i = 0; i < 10; i++) {
            login("ninguem@email.com", "errada-" + i).andExpect(status().isUnauthorized());
        }
        login("ninguem@email.com", "errada").andExpect(status().isTooManyRequests());
    }

    @Test
    void acertarASenhaZeraAContagem() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        for (int rodada = 0; rodada < 2; rodada++) {
            for (int i = 0; i < 9; i++) {
                login("ana@email.com", "errada-" + i).andExpect(status().isUnauthorized());
            }
            login("ana@email.com", SENHA_PADRAO).andExpect(status().isOk());
        }
    }

    @Test
    void chutesAoMesmoTempoNaoPassamDoLimite() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");
        List<Callable<Integer>> chutes = IntStream.range(0, 30).<Callable<Integer>>mapToObj(i ->
                () -> login("ana@email.com", "errada-" + i).andReturn().getResponse().getStatus()).toList();

        List<Integer> respostas;
        try (ExecutorService juntos = Executors.newFixedThreadPool(15)) {
            respostas = juntos.invokeAll(chutes).stream().map(resposta -> resposta.resultNow()).toList();
        }

        assertThat(respostas).filteredOn(s -> s == 401).hasSize(10);
        assertThat(respostas).filteredOn(s -> s == 429).hasSize(20);
    }

    @Test
    void umEnderecoNaoCriaContasSemLimite() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");
        for (int i = 0; i < 20; i++) {
            autocadastrarCliente("studio-aurora", "Robo", "11987654321", "robo" + i + "@email.com");
        }

        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAutocadastro("studio-aurora", "Robo", "11987654321", "robo20@email.com")))
                .andExpect(status().isTooManyRequests());
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .with(pedido -> {
                            pedido.setRemoteAddr("203.0.113.9");
                            return pedido;
                        })
                        .content(corpoDeAutocadastro("studio-aurora", "Nina", "11987654321", "nina@email.com")))
                .andExpect(status().isCreated());
    }

    @Test
    void aDemonstracaoSoExisteQuandoLigada() throws Exception {
        mvc.perform(post("/demonstracao")).andExpect(status().isNotFound());
        assertThat(contar("SELECT count(*) FROM empresa")).isZero();
    }

    private ResultActions ver(String rota, String token) throws Exception {
        return mvc.perform(get(rota).header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions login(String email, String senha) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"codigoEmpresa":"studio-aurora","email":"%s","senha":"%s"}
                """.formatted(email, senha)));
    }

    private ResultActions trocarSenha(String token, String atual, String nova) throws Exception {
        return mvc.perform(put("/me/senha").header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"senhaAtual":"%s","novaSenha":"%s"}
                        """.formatted(atual, nova)));
    }
}
