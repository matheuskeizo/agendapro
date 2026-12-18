package com.matheus.agendapro.shared.excecao;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class TratadorGlobalDeExcecoesTest {

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ControladorQueFalha())
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveTraduzirParametroInvalidoPara400() throws Exception {
        mockMvc.perform(get("/falha/parametro"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"))
                .andExpect(jsonPath("$.detail").value("tamanho fora do limite"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void deveTraduzirCredenciaisInvalidasPara401() throws Exception {
        mockMvc.perform(get("/falha/credenciais"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("CREDENCIAIS_INVALIDAS"));
    }

    @Test
    void deveTraduzirConflitosPara409() throws Exception {
        mockMvc.perform(get("/falha/email"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_JA_CADASTRADO"));
        mockMvc.perform(get("/falha/codigo"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CODIGO_DE_EMPRESA_EM_USO"));
    }

    @Test
    void deveTraduzirUsuarioNaoEncontradoPara404() throws Exception {
        mockMvc.perform(get("/falha/usuario"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("USUARIO_NAO_ENCONTRADO"));
    }

    @Test
    void deveTraduzirFalhaDeAutenticacaoLancadaNoControllerPara401() throws Exception {
        mockMvc.perform(get("/falha/autenticacao"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"))
                .andExpect(content().string(not(containsString("token adulterado"))));
    }

    @Test
    void deveTraduzirAcessoNegadoLancadoNoControllerPara403() throws Exception {
        mockMvc.perform(get("/falha/acesso"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    @Test
    void naoDeveVazarOsDetalhesDeUmErroInesperado() throws Exception {
        mockMvc.perform(get("/falha/inesperada"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERRO_INTERNO"))
                .andExpect(content().string(not(containsString("senha-do-banco"))));
    }

    @RestController
    static class ControladorQueFalha {

        @GetMapping("/falha/parametro")
        String parametro() {
            throw new ParametroInvalidoException("tamanho fora do limite");
        }

        @GetMapping("/falha/credenciais")
        String credenciais() {
            throw new CredenciaisInvalidasException();
        }

        @GetMapping("/falha/email")
        String email() {
            throw new EmailJaCadastradoException();
        }

        @GetMapping("/falha/codigo")
        String codigo() {
            throw new CodigoDeEmpresaEmUsoException();
        }

        @GetMapping("/falha/usuario")
        String usuario() {
            throw new UsuarioNaoEncontradoException();
        }

        @GetMapping("/falha/autenticacao")
        String autenticacao() {
            throw new BadCredentialsException("token adulterado");
        }

        @GetMapping("/falha/acesso")
        String acesso() {
            throw new AccessDeniedException("só admin");
        }

        @GetMapping("/falha/inesperada")
        String inesperada() {
            throw new IllegalStateException("falhou ao conectar com senha-do-banco");
        }
    }
}
