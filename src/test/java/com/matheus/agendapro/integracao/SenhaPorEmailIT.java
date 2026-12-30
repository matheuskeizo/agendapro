package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.matheus.agendapro.notificacao.service.CarteiroService;

class SenhaPorEmailIT extends IntegracaoBase {

    private static final String NOVA = "senha-nova-456";

    @Autowired
    private CarteiroService carteiro;

    private String admin;

    @BeforeEach
    void criarEmpresa() throws Exception {
        admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
    }

    @Test
    void oLinkTrocaASenhaUmaVezSoEDerrubaAsSessoes() throws Exception {
        pedir(" Studio-Aurora ", "ANA@email.com").andExpect(status().isAccepted());
        String codigo = codigoDoEmail();

        trocar(codigo, NOVA).andExpect(status().isNoContent());

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isUnauthorized());
        entrar("studio-aurora", "ana@email.com", NOVA);
        trocar(codigo, "outra-senha-789").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("LINK_DE_SENHA_INVALIDO"));
        assertThat(contar("SELECT count(*) FROM auditoria WHERE descricao = 'Criou uma senha nova pelo link do e-mail'"))
                .isEqualTo(1);
    }

    @Test
    void contaQueNaoExisteOuSemAcessoRecebeAMesmaRespostaENenhumEmail() throws Exception {
        Long caio = cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        mvc.perform(post("/usuarios/" + caio + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)));

        for (String[] conta : List.of(new String[] {"studio-aurora", "ninguem@email.com"},
                new String[] {"nao-existe", "ana@email.com"}, new String[] {"studio-aurora", "caio@email.com"})) {
            String corpo = pedir(conta[0], conta[1]).andExpect(status().isAccepted())
                    .andReturn().getResponse().getContentAsString();
            assertThat(corpo).isEmpty();
        }
        assertThat(contar("SELECT count(*) FROM notificacao")).isZero();
    }

    @Test
    void quemPerdeOAcessoDepoisDePedirNaoUsaOLink() throws Exception {
        Long caio = cadastrarUsuario(admin, "Caio", "caio@email.com", "RECEPCAO");
        pedir("studio-aurora", "caio@email.com");
        String codigo = codigoDoEmail();
        mvc.perform(post("/usuarios/" + caio + "/desativar").header(HttpHeaders.AUTHORIZATION, bearer(admin)));

        trocar(codigo, NOVA).andExpect(status().isBadRequest());
    }

    @Test
    void oCodigoDoEmailNaoServeDeLoginNemOTokenDeLoginServeDeCodigo() throws Exception {
        pedir("studio-aurora", "ana@email.com");

        mvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(codigoDoEmail()))).andExpect(status().isUnauthorized());
        trocar(admin, NOVA).andExpect(status().isBadRequest());
        trocar("qualquer-coisa", NOVA).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("LINK_DE_SENHA_INVALIDO"));
        entrar("studio-aurora", "ana@email.com", SENHA_PADRAO);
    }

    @Test
    void oLinkNaoFicaGuardadoDepoisDeEnviado() throws Exception {
        pedir("studio-aurora", "ana@email.com");
        carteiro.enviarPendentes();

        assertThat(contar("SELECT count(*) FROM notificacao WHERE enviada_em IS NOT NULL AND texto NOT LIKE '%nova-senha%'"))
                .isEqualTo(1);
    }

    @Test
    void ninguemEncheACaixaDeEntradaDosOutros() throws Exception {
        for (int i = 0; i < 3; i++) {
            pedir("studio-aurora", "ana@email.com").andExpect(status().isAccepted());
        }
        pedir("studio-aurora", "ana@email.com").andExpect(status().isTooManyRequests());
        for (int i = 0; i < 3; i++) {
            pedir("studio-aurora", "ninguem@email.com").andExpect(status().isAccepted());
        }
        pedir("studio-aurora", "ninguem@email.com").andExpect(status().isTooManyRequests());
    }

    @Test
    void criarASenhaNovaDestravaOLogin() throws Exception {
        for (int i = 0; i < 11; i++) {
            mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(
                    "{\"codigoEmpresa\":\"studio-aurora\",\"email\":\"ana@email.com\",\"senha\":\"errada\"}"));
        }
        pedir("studio-aurora", "ana@email.com").andExpect(status().isAccepted());

        trocar(codigoDoEmail(), NOVA).andExpect(status().isNoContent());

        entrar("studio-aurora", "ana@email.com", NOVA);
    }

    private ResultActions pedir(String empresa, String email) throws Exception {
        return mvc.perform(post("/auth/esqueci-a-senha").contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigoEmpresa\":\"%s\",\"email\":\"%s\"}".formatted(empresa, email)));
    }

    private ResultActions trocar(String codigo, String senha) throws Exception {
        return mvc.perform(post("/auth/nova-senha").contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"%s\",\"novaSenha\":\"%s\"}".formatted(codigo, senha)));
    }

    private String codigoDoEmail() {
        String texto = jdbc.queryForObject("SELECT texto FROM notificacao ORDER BY id DESC LIMIT 1", String.class);
        return texto.replaceAll("(?s).*/nova-senha#(\\S+).*", "$1");
    }
}
