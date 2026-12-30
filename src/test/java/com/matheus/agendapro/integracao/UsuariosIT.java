package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class UsuariosIT extends IntegracaoBase {

    @Test
    void deveExigirTokenParaCadastrarEListar() throws Exception {
        mvc.perform(post("/usuarios").contentType(MediaType.APPLICATION_JSON).content(usuario("Bia", "bia@email.com", "RECEPCAO")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
        mvc.perform(get("/usuarios"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveDeixarOAdminCadastrarUmProfissionalNaPropriaEmpresa() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Bia Lima", "Bia@Email.com", "PROFISSIONAL")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.email").value("bia@email.com"))
                .andExpect(jsonPath("$.papel").value("PROFISSIONAL"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());

        Long empresaDaBia = jdbc.queryForObject("SELECT empresa_id FROM usuario WHERE email = 'bia@email.com'", Long.class);
        Long empresaDaAna = jdbc.queryForObject("SELECT empresa_id FROM usuario WHERE email = 'ana@email.com'", Long.class);
        assertThat(empresaDaBia).isEqualTo(empresaDaAna);
        String hash = jdbc.queryForObject("SELECT senha_hash FROM usuario WHERE email = 'bia@email.com'", String.class);
        assertThat(hash).startsWith("$2").doesNotContain(SENHA_PADRAO);
    }

    @Test
    void ousuarioCriadoDevePoderEntrarEVerOProprioPerfil() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Caio", "caio@email.com", "RECEPCAO")))
                .andExpect(status().isCreated());

        String token = entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("RECEPCAO"))
                .andExpect(jsonPath("$.empresa.codigo").value("studio-aurora"));
    }

    @Test
    void deveNegarUsuariosParaQuemNaoEAdmin() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Bia", "bia@email.com", "PROFISSIONAL")))
                .andExpect(status().isCreated());
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Caio", "caio@email.com", "RECEPCAO")))
                .andExpect(status().isCreated());

        for (String email : new String[] {"bia@email.com", "caio@email.com"}) {
            String token = entrar("studio-aurora", email, SENHA_PADRAO);

            mvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
            mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(token))
                            .contentType(MediaType.APPLICATION_JSON).content(usuario("Dani", "dani@email.com", "RECEPCAO")))
                    .andExpect(status().isForbidden());
        }
        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'dani@email.com'")).isZero();
    }

    @Test
    void naoDeveCriarAdminNemClientePorEstaRota() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        for (String papel : new String[] {"ADMIN", "CLIENTE"}) {
            mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON).content(usuario("Fulano", "fulano@email.com", papel)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        }
        assertThat(contar("SELECT count(*) FROM usuario")).isEqualTo(1);
    }

    @Test
    void deveRecusarEmailRepetidoNaMesmaEmpresaMesmoComOutraCaixa() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Bia", "bia@email.com", "RECEPCAO")))
                .andExpect(status().isCreated());

        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Outra Bia", "BIA@email.com", "PROFISSIONAL")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));
        // o e-mail do próprio admin também conta
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Ana 2", "ANA@email.com", "RECEPCAO")))
                .andExpect(status().isConflict());

        assertThat(contar("SELECT count(*) FROM usuario")).isEqualTo(2);
    }

    @Test
    void devePermitirOMesmoEmailEmOutraEmpresa() throws Exception {
        String adminAurora = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        String adminLuna = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(adminAurora))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Bia", "bia@email.com", "PROFISSIONAL")))
                .andExpect(status().isCreated());

        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(adminLuna))
                        .contentType(MediaType.APPLICATION_JSON).content(usuario("Bia", "bia@email.com", "PROFISSIONAL")))
                .andExpect(status().isCreated());

        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'bia@email.com'")).isEqualTo(2);
    }

    @Test
    void deveListarSoOsUsuariosDaPropriaEmpresaOrdenadosPorNome() throws Exception {
        String adminAurora = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        String adminLuna = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        for (String[] pessoa : new String[][] {{"Zeca", "zeca@email.com"}, {"Bia", "bia@email.com"}}) {
            mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(adminAurora))
                            .contentType(MediaType.APPLICATION_JSON).content(usuario(pessoa[0], pessoa[1], "PROFISSIONAL")))
                    .andExpect(status().isCreated());
        }

        mvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(adminAurora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.conteudo[0].nome").value("Bia"))
                .andExpect(jsonPath("$.conteudo[2].nome").value("Zeca"))
                .andExpect(jsonPath("$.conteudo[?(@.email == 'lia@email.com')]").isEmpty());
        mvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(adminLuna)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].email").value("lia@email.com"));
    }

    @Test
    void devePaginarAListagem() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        for (String nome : new String[] {"Bia", "Caio", "Dani"}) {
            mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(usuario(nome, nome.toLowerCase() + "@email.com", "RECEPCAO")))
                    .andExpect(status().isCreated());
        }

        mvc.perform(get("/usuarios").param("pagina", "1").param("tamanho", "3").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1))
                .andExpect(jsonPath("$.tamanho").value(3))
                .andExpect(jsonPath("$.totalElementos").value(4))
                .andExpect(jsonPath("$.totalPaginas").value(2))
                .andExpect(jsonPath("$.conteudo.length()").value(1));
    }

    @Test
    void deveRecusarTamanhoDePaginaForaDoLimite() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        mvc.perform(get("/usuarios").param("tamanho", "101").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void aEmpresaDoCorpoDaRequisicaoNuncaDecideOndeOUsuarioFicaGravado() throws Exception {
        String adminAurora = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        cadastrarEmpresa("studio-luna", "lia@email.com");
        Long idDaLuna = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-luna'", Long.class);

        // tenta empurrar o usuário pra Luna usando o token da Aurora; a API pode aceitar ou recusar o
        // campo a mais, mas em nenhum caso o usuário pode cair na empresa errada
        mvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(adminAurora))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome":"Intrusa","email":"intrusa@email.com","senha":"%s","papel":"RECEPCAO","empresaId":%d}
                        """.formatted(SENHA_PADRAO, idDaLuna)));

        assertThat(contar("SELECT count(*) FROM usuario WHERE empresa_id = ?", idDaLuna)).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'intrusa@email.com' AND empresa_id = ?", idDaLuna))
                .isZero();
    }

    @Test
    void deveFiltrarPorPapelSemMisturarOsClientes() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        cadastrarUsuario(admin, "Bia", "bia@email.com", "PROFISSIONAL");
        cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        autocadastrarCliente("studio-aurora", "Joana", "11987654321", "joana@email.com");

        mvc.perform(get("/usuarios").param("papel", "RECEPCAO").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.conteudo[0].email").value("caio@email.com"));
        mvc.perform(get("/usuarios").param("papel", "GERENTE").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void quemSaiuDaEquipeDeixaDeEntrarEPodeVoltar() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        Long caio = cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        String login = """
                {"codigoEmpresa":"studio-aurora","email":"caio@email.com","senha":"%s"}
                """.formatted(SENHA_PADRAO);

        mvc.perform(post("/usuarios/" + caio + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));

        mvc.perform(post("/usuarios/" + caio + "/ativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true));
        entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);
    }

    @Test
    void naoDeveDesativarOAdminNemOLoginDoClientePorEstaRota() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        autocadastrarCliente("studio-aurora", "Joana", "11987654321", "joana@email.com");

        for (String email : new String[] {"ana@email.com", "joana@email.com"}) {
            Long id = jdbc.queryForObject("SELECT id FROM usuario WHERE email = ?", Long.class, email);
            mvc.perform(post("/usuarios/" + id + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
        }
        assertThat(contar("SELECT count(*) FROM usuario WHERE NOT ativo")).isZero();
    }

    @Test
    void soOAdminDaPropriaEmpresaMexeNoAcesso() throws Exception {
        String adminAurora = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        String adminLuna = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        Long bia = cadastrarUsuario(adminAurora, "Bia", "bia@email.com", "PROFISSIONAL");
        cadastrarUsuario(adminAurora, "Caio", "caio@email.com", "RECEPCAO");
        String recepcao = entrar("studio-aurora", "caio@email.com", SENHA_PADRAO);

        mvc.perform(post("/usuarios/" + bia + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(adminLuna)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("USUARIO_NAO_ENCONTRADO"));
        mvc.perform(post("/usuarios/" + bia + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(recepcao)))
                .andExpect(status().isForbidden());
        assertThat(contar("SELECT count(*) FROM usuario WHERE NOT ativo")).isZero();
    }

    private static String usuario(String nome, String email, String papel) {
        return """
                {"nome":"%s","email":"%s","senha":"%s","papel":"%s"}
                """.formatted(nome, email, SENHA_PADRAO, papel);
    }
}
