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
import org.springframework.web.bind.annotation.PathVariable;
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
    void deveTraduzirRecursoNaoEncontradoPara404ComOCodigoDeCadaRecurso() throws Exception {
        mockMvc.perform(get("/falha/servico"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("SERVICO_NAO_ENCONTRADO"))
                .andExpect(jsonPath("$.timestamp").exists());
        mockMvc.perform(get("/falha/profissional"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("PROFISSIONAL_NAO_ENCONTRADO"));
        mockMvc.perform(get("/falha/horario"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("HORARIO_NAO_ENCONTRADO"));
        mockMvc.perform(get("/falha/bloqueio"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("BLOQUEIO_NAO_ENCONTRADO"));
        mockMvc.perform(get("/falha/cliente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CLIENTE_NAO_ENCONTRADO"));
        mockMvc.perform(get("/falha/empresa"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("EMPRESA_NAO_ENCONTRADA"));
    }

    @Test
    void deveTraduzirConflitosDaAgendaPara409ComOCodigoDeCadaUm() throws Exception {
        mockMvc.perform(get("/falha/nome-de-servico"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("NOME_DE_SERVICO_EM_USO"));
        mockMvc.perform(get("/falha/usuario-vinculado"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("USUARIO_JA_VINCULADO"));
        mockMvc.perform(get("/falha/horario-sobreposto"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("HORARIO_SOBREPOSTO"));
        mockMvc.perform(get("/falha/email-de-cliente"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_DE_CLIENTE_EM_USO"));
    }

    @Test
    void deveTraduzirParametroDeCaminhoOuQueryComTipoErradoPara400() throws Exception {
        mockMvc.perform(get("/falha/numero/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"))
                .andExpect(jsonPath("$.detail").value("O valor informado para 'id' tem formato inválido."));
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

        @GetMapping("/falha/servico")
        String servico() {
            throw RecursoNaoEncontradoException.servico();
        }

        @GetMapping("/falha/profissional")
        String profissional() {
            throw RecursoNaoEncontradoException.profissional();
        }

        @GetMapping("/falha/horario")
        String horario() {
            throw RecursoNaoEncontradoException.horario();
        }

        @GetMapping("/falha/bloqueio")
        String bloqueio() {
            throw RecursoNaoEncontradoException.bloqueio();
        }

        @GetMapping("/falha/cliente")
        String cliente() {
            throw RecursoNaoEncontradoException.cliente();
        }

        @GetMapping("/falha/empresa")
        String empresa() {
            throw RecursoNaoEncontradoException.empresa();
        }

        @GetMapping("/falha/email-de-cliente")
        String emailDeCliente() {
            throw ConflitoException.emailDeClienteEmUso();
        }

        @GetMapping("/falha/nome-de-servico")
        String nomeDeServico() {
            throw ConflitoException.nomeDeServicoEmUso();
        }

        @GetMapping("/falha/usuario-vinculado")
        String usuarioVinculado() {
            throw ConflitoException.usuarioJaVinculado();
        }

        @GetMapping("/falha/horario-sobreposto")
        String horarioSobreposto() {
            throw ConflitoException.horarioSobreposto();
        }

        @GetMapping("/falha/numero/{id}")
        String numero(@PathVariable Long id) {
            return "ok " + id;
        }

        @GetMapping("/falha/inesperada")
        String inesperada() {
            throw new IllegalStateException("falhou ao conectar com senha-do-banco");
        }
    }
}
