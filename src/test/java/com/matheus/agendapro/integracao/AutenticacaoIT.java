package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

class AutenticacaoIT extends IntegracaoBase {

    @Test
    void deveEmitirTokenBearerNoLogin() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(login("studio-aurora", "ana@email.com", SENHA_PADRAO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiraEmSegundos").value(3600));
    }

    @Test
    void deveAceitarCodigoEEmailEmQualquerCaixa() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login(" STUDIO-Aurora ", "ANA@Email.com", SENHA_PADRAO)))
                .andExpect(status().isOk());
    }

    @Test
    void oTokenDeveLevarAoPerfilCertoComEmpresaEPapel() throws Exception {
        String token = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@email.com"))
                .andExpect(jsonPath("$.papel").value("ADMIN"))
                .andExpect(jsonPath("$.empresa.codigo").value("studio-aurora"))
                .andExpect(jsonPath("$.empresa.fusoHorario").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    @Test
    void deveDarExatamenteAMesmaRespostaParaEmpresaEmailSenhaEUsuarioInativo() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");
        cadastrarEmpresa("studio-inativo", "inativo@email.com");
        jdbc.update("UPDATE usuario SET ativo = false WHERE email = 'inativo@email.com'");

        String empresaErrada = respostaDoLoginRecusado(login("nao-existe", "ana@email.com", SENHA_PADRAO));
        String emailErrado = respostaDoLoginRecusado(login("studio-aurora", "ninguem@email.com", SENHA_PADRAO));
        String senhaErrada = respostaDoLoginRecusado(login("studio-aurora", "ana@email.com", "senha-errada-999"));
        String inativo = respostaDoLoginRecusado(login("studio-inativo", "inativo@email.com", SENHA_PADRAO));

        assertThat(empresaErrada).isEqualTo(emailErrado).isEqualTo(senhaErrada).isEqualTo(inativo);
    }

    @Test
    void deveRecusarLoginComSenhaDeMaisDe72Bytes() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("studio-aurora", "ana@email.com", "é".repeat(40))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
    }

    @Test
    void deveManterOMesmoEmailEmDuasEmpresasSemUmaEnxergarAOutra() throws Exception {
        String tokenAurora = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        String tokenLuna = cadastrarEmpresaEEntrar("studio-luna", "ana@email.com");

        assertThat(contar("SELECT count(*) FROM usuario WHERE email = 'ana@email.com'")).isEqualTo(2);
        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(tokenAurora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empresa.codigo").value("studio-aurora"));
        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(tokenLuna)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.empresa.codigo").value("studio-luna"));
    }

    @Test
    void oLoginDeUmaEmpresaNaoAbreAContaDeOutra() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");
        cadastrarEmpresa("studio-luna", "bia@email.com");

        // a Bia só existe na Luna: com o código da Aurora o login falha
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login("studio-aurora", "bia@email.com", SENHA_PADRAO)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
    }

    @Test
    void deveExigirTokenNasRotasProtegidas() throws Exception {
        mvc.perform(get("/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
        mvc.perform(get("/usuarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    @Test
    void deveRecusarTokenAdulterado() throws Exception {
        String token = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(token + "x")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    @Test
    void deveExigirOsTresCamposNoLogin() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
    }

    private static String login(String codigoEmpresa, String email, String senha) {
        return """
                {"codigoEmpresa":"%s","email":"%s","senha":"%s"}
                """.formatted(codigoEmpresa, email, senha);
    }

    /** Devolve status, codigo e detail do erro: o que a pessoa de fora consegue observar (sem o timestamp). */
    private String respostaDoLoginRecusado(String corpo) throws Exception {
        String resposta = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        return "%s|%s|%s".formatted(
                JsonPath.<Integer>read(resposta, "$.status"),
                JsonPath.<String>read(resposta, "$.codigo"),
                JsonPath.<String>read(resposta, "$.detail"));
    }
}
