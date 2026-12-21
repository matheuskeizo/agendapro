package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Clientes de ponta a ponta: cadastro pela equipe, autocadastro, login do cliente e permissões. */
class ClientesIT extends IntegracaoBase {

    private String admin;
    private String recepcao;

    @BeforeEach
    void criarEmpresaERecepcao() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        cadastrarUsuario(admin, "Rita Alves", "rita@email.com", "RECEPCAO");
        recepcao = entrar("studio-aurora", "rita@email.com", SENHA_PADRAO);
    }

    // ---------- cadastro pela equipe ----------

    @Test
    void aRecepcaoDeveCadastrarClienteSemLoginGuardandoSoOsDigitosDoTelefone() throws Exception {
        String resposta = mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"  Joana Dias \",\"telefone\":\"(11) 98765-4321\",\"email\":\"Joana@Email.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Joana Dias"))
                .andExpect(jsonPath("$.telefone").value("11987654321"))
                .andExpect(jsonPath("$.email").value("joana@email.com"))
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").value(true))
                .andReturn().getResponse().getContentAsString();
        Long id = idDe(resposta);

        mvc.perform(get("/clientes/" + id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Joana Dias"));
        assertThat(jdbc.queryForObject("SELECT telefone FROM cliente WHERE id = ?", String.class, id))
                .isEqualTo("11987654321");
        assertThat(contar("SELECT count(*) FROM cliente WHERE id = ? AND usuario_id IS NULL", id)).isEqualTo(1);
    }

    @Test
    void deveAceitarClientesSemEmailEmQuantidadeEQuemNaoTemEmailNaoEntraNaRegraDeUnico() throws Exception {
        cadastrarCliente(recepcao, "Sem Email Um", "11911112222", null);
        cadastrarCliente(recepcao, "Sem Email Dois", "11911113333", null);
        mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Email Vazio\",\"telefone\":\"11911114444\",\"email\":\"\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").doesNotExist());

        assertThat(contar("SELECT count(*) FROM cliente WHERE email IS NULL")).isEqualTo(3);
    }

    @Test
    void deveListarOrdenadoBuscarPorNomeFiltrarPorAtivoEPaginar() throws Exception {
        cadastrarCliente(recepcao, "Maria Souza", "11911110001", null);
        Long joana = cadastrarCliente(recepcao, "Joana Dias", "11911110002", null);
        cadastrarCliente(recepcao, "Joaquim Lima", "11911110003", null);
        mvc.perform(put("/clientes/" + joana).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana Dias\",\"telefone\":\"11911110002\",\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Joana Dias", "Joaquim Lima", "Maria Souza")));
        mvc.perform(get("/clientes").param("busca", "JOA").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Joana Dias", "Joaquim Lima")));
        mvc.perform(get("/clientes").param("busca", "joa").param("ativo", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Joaquim Lima")));
        mvc.perform(get("/clientes").param("ativo", "false").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(jsonPath("$.conteudo[*].nome").value(contains("Joana Dias")));
        mvc.perform(get("/clientes").param("tamanho", "2").param("pagina", "1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(jsonPath("$.conteudo.length()").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(2));
        // o % da busca é um % de verdade, não um coringa que traz todo mundo
        mvc.perform(get("/clientes").param("busca", "%").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(jsonPath("$.totalElementos").value(0));
        mvc.perform(get("/clientes").param("tamanho", "101").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveRecusarDadosInvalidosSemGravarNada() throws Exception {
        mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana\",\"telefone\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana\",\"telefone\":\"11987654321\",\"email\":\"isto-nao-e-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));

        assertThat(contar("SELECT count(*) FROM cliente")).isZero();
    }

    // ---------- e-mail único ----------

    @Test
    void oEmailDoClienteDeveSerUnicoNaEmpresaEOAutocadastroNaoAssumeAFichaDaRecepcao() throws Exception {
        cadastrarCliente(recepcao, "Joana Dias", "11987654321", "joana@email.com");

        mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outra Joana\",\"telefone\":\"11911112222\",\"email\":\"JOANA@email.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_DE_CLIENTE_EM_USO"));
        // sem confirmação por e-mail, a conta nova não vira dona da ficha que a recepção já criou
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAutocadastro("studio-aurora", "Joana Dias", "11987654321", "joana@email.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));

        assertThat(contar("SELECT count(*) FROM cliente")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM usuario WHERE papel = 'CLIENTE'")).isZero();
    }

    @Test
    void oAutocadastroDeveRecusarEmailQueJaEDeUmLoginDaEquipe() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAutocadastro("studio-aurora", "Ana Clone", "11987654321", "ana@email.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));

        assertThat(contar("SELECT count(*) FROM cliente")).isZero();
    }

    @Test
    void oMesmoEmailPodeSerClienteEmDuasEmpresas() throws Exception {
        cadastrarEmpresa("studio-luna", "lia@email.com");

        autocadastrarCliente("studio-aurora", "Joana Dias", "11987654321", "joana@email.com");
        autocadastrarCliente("studio-luna", "Joana Dias", "11987654321", "joana@email.com");

        assertThat(contar("SELECT count(*) FROM cliente WHERE email = 'joana@email.com'")).isEqualTo(2);
        assertThat(contar("SELECT count(DISTINCT empresa_id) FROM cliente WHERE email = 'joana@email.com'"))
                .isEqualTo(2);
    }

    // ---------- autocadastro e login do cliente ----------

    @Test
    void oClienteDeveCriarAContaEntrarEVerEEditarAPropriaFicha() throws Exception {
        Long ficha = autocadastrarCliente("studio-aurora", "Joana Dias", "(11) 98765-4321", "joana@email.com");

        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'joana@email.com' AND papel = 'CLIENTE' AND ativo"))
                .isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM cliente c JOIN usuario u ON u.id = c.usuario_id "
                + "WHERE c.id = ? AND u.email = 'joana@email.com'", ficha)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT senha_hash FROM usuario WHERE email = 'joana@email.com'", String.class))
                .startsWith("$2")
                .doesNotContain(SENHA_PADRAO);

        String joana = entrar("studio-aurora", "joana@email.com", SENHA_PADRAO);
        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(joana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("CLIENTE"));
        mvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(joana)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ficha.intValue()))
                .andExpect(jsonPath("$.telefone").value("11987654321"))
                .andExpect(jsonPath("$.email").value("joana@email.com"))
                .andExpect(jsonPath("$.usuarioId").exists());

        mvc.perform(put("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(joana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana D. Dias\",\"telefone\":\"(11) 3333-4444\",\"email\":\"outro@email.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Joana D. Dias"))
                .andExpect(jsonPath("$.telefone").value("1133334444"))
                .andExpect(jsonPath("$.email").value("joana@email.com"));
        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'joana@email.com' AND nome = 'Joana D. Dias'"))
                .isEqualTo(1);
    }

    @Test
    void oCodigoDaEmpresaNoAutocadastroNaoDependeDeCaixaNemDeEspacos() throws Exception {
        autocadastrarCliente(" Studio-AURORA ", "Joana Dias", "11987654321", "joana@email.com");

        assertThat(contar("SELECT count(*) FROM cliente c JOIN empresa e ON e.id = c.empresa_id "
                + "WHERE e.codigo = 'studio-aurora'")).isEqualTo(1);
    }

    @Test
    void oAutocadastroDeveRecusarEmpresaInexistenteSenhaCurtaETelefoneInvalido() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAutocadastro("nao-existe", "Joana", "11987654321", "joana@email.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("EMPRESA_NAO_ENCONTRADA"));
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigoEmpresa":"studio-aurora","nome":"Joana","telefone":"11987654321",
                                 "email":"joana@email.com","senha":"curta"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeAutocadastro("studio-aurora", "Joana", "123", "joana@email.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        assertThat(contar("SELECT count(*) FROM cliente")).isZero();
        assertThat(contar("SELECT count(*) FROM usuario WHERE papel = 'CLIENTE'")).isZero();
    }

    @Test
    void doisAutocadastrosSimultaneosComOMesmoEmailDevemDarUmSucessoEUmConflito() throws Exception {
        CountDownLatch largada = new CountDownLatch(1);
        Callable<Integer> pedido = () -> {
            largada.await();
            return mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                            .content(corpoDeAutocadastro("studio-aurora", "Joana", "11987654321", "joana@email.com")))
                    .andReturn().getResponse().getStatus();
        };
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> primeiro = pool.submit(pedido);
            Future<Integer> segundo = pool.submit(pedido);
            largada.countDown();

            List<Integer> statuses = List.of(primeiro.get(30, TimeUnit.SECONDS), segundo.get(30, TimeUnit.SECONDS));

            // o índice único do banco desempata: um passa, o outro leva 409 (e nunca um 500)
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }
        assertThat(contar("SELECT count(*) FROM cliente WHERE email = 'joana@email.com'")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'joana@email.com'")).isEqualTo(1);
    }

    // ---------- login segue a ficha ----------

    @Test
    void desativarAFichaDeveBloquearOLoginEReativarDeveLiberar() throws Exception {
        Long ficha = autocadastrarCliente("studio-aurora", "Joana Dias", "11987654321", "joana@email.com");
        String corpoBase = "{\"nome\":\"Joana Dias\",\"telefone\":\"11987654321\",\"email\":\"joana@email.com\",\"ativo\":%s}";

        mvc.perform(put("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoBase.formatted("false")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigoEmpresa\":\"studio-aurora\",\"email\":\"joana@email.com\",\"senha\":\"%s\"}"
                                .formatted(SENHA_PADRAO)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));

        mvc.perform(put("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON).content(corpoBase.formatted("true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
        assertThat(entrar("studio-aurora", "joana@email.com", SENHA_PADRAO)).isNotBlank();
    }

    @Test
    void oEmailDeQuemTemLoginNaoMudaPelaFichaMasONomeSim() throws Exception {
        Long ficha = autocadastrarCliente("studio-aurora", "Joana Dias", "11987654321", "joana@email.com");

        mvc.perform(put("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana Dias\",\"telefone\":\"11987654321\",\"email\":\"outro@email.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        mvc.perform(put("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana Silva\",\"telefone\":\"11987654321\",\"email\":\"joana@email.com\"}"))
                .andExpect(status().isOk());

        assertThat(contar("SELECT count(*) FROM cliente WHERE id = ? AND email = 'joana@email.com'", ficha)).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'joana@email.com' AND nome = 'Joana Silva'"))
                .isEqualTo(1);
    }

    @Test
    void oClienteSemLoginPodeTrocarDeEmailEDeixarDeTer() throws Exception {
        Long ficha = cadastrarCliente(recepcao, "Joana Dias", "11987654321", "joana@email.com");

        mvc.perform(put("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana Dias\",\"telefone\":\"11987654321\",\"email\":\"novo@email.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("novo@email.com"));
        mvc.perform(put("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana Dias\",\"telefone\":\"11987654321\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").doesNotExist());

        assertThat(contar("SELECT count(*) FROM cliente WHERE id = ? AND email IS NULL", ficha)).isEqualTo(1);
    }

    // ---------- permissões ----------

    @Test
    void oClienteNaoDeveVerNemEditarNemCadastrarFichasDeOutros() throws Exception {
        Long outro = cadastrarCliente(recepcao, "Maria Souza", "11911112222", "maria@email.com");
        autocadastrarCliente("studio-aurora", "Joana Dias", "11987654321", "joana@email.com");
        String joana = entrar("studio-aurora", "joana@email.com", SENHA_PADRAO);

        mvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(joana)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        mvc.perform(get("/clientes/" + outro).header(HttpHeaders.AUTHORIZATION, bearer(joana)))
                .andExpect(status().isForbidden());
        mvc.perform(put("/clientes/" + outro).header(HttpHeaders.AUTHORIZATION, bearer(joana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Invadida\",\"telefone\":\"11900000000\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(joana))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Plantada\",\"telefone\":\"11900000000\"}"))
                .andExpect(status().isForbidden());

        assertThat(contar("SELECT count(*) FROM cliente WHERE id = ? AND nome = 'Maria Souza'", outro)).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM cliente WHERE nome = 'Plantada'")).isZero();
    }

    @Test
    void oProfissionalNaoDeveAcessarFichasDeClientes() throws Exception {
        cadastrarUsuario(admin, "Bia Lima", "bia@email.com", "PROFISSIONAL");
        String bia = entrar("studio-aurora", "bia@email.com", SENHA_PADRAO);

        mvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(bia)))
                .andExpect(status().isForbidden());
    }

    @Test
    void aEquipeNaoTemFichaEmMeEOAdminEARecepcaoCuidamDasFichas() throws Exception {
        mvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isForbidden());

        Long ficha = cadastrarCliente(admin, "Joana Dias", "11987654321", null);
        mvc.perform(get("/clientes/" + ficha).header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isOk());
    }

    @Test
    void semTokenNaoSeChegaNasFichas() throws Exception {
        mvc.perform(get("/clientes")).andExpect(status().isUnauthorized());
        mvc.perform(get("/clientes/me")).andExpect(status().isUnauthorized());
    }
}
