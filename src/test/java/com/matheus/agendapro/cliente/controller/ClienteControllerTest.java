package com.matheus.agendapro.cliente.controller;

import static org.hamcrest.Matchers.hasItems;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.cliente.dto.ClienteRequest;
import com.matheus.agendapro.cliente.dto.ClienteResponse;
import com.matheus.agendapro.cliente.dto.PerfilDoClienteRequest;
import com.matheus.agendapro.cliente.service.ClienteService;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.ConflitoException;
import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;
import com.matheus.agendapro.shared.excecao.TratadorGlobalDeExcecoes;
import com.matheus.agendapro.usuario.model.Papel;

@ExtendWith(MockitoExtension.class)
class ClienteControllerTest {

    private static final String VALIDO = "{\"nome\":\"Joana Dias\",\"telefone\":\"(11) 98765-4321\"}";

    @Mock
    private ClienteService service;

    @Mock
    private SessaoAtual sessao;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ClienteController(service, sessao))
                .setControllerAdvice(new TratadorGlobalDeExcecoes())
                .build();
    }

    @Test
    void deveCadastrarNaEmpresaDoTokenERetornar201() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.cadastrar(3L, new ClienteRequest("Joana Dias", "(11) 98765-4321", null, null)))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", null, null, true));

        mockMvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.telefone").value("11987654321"))
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.empresaId").doesNotExist());
    }

    @Test
    void deveListarComPaginacaoPadraoESemFiltros() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.listar(3L, null, null, 0, 20)).thenReturn(new PaginaResponse<>(
                List.of(new ClienteResponse(8L, "Joana Dias", "11987654321", null, null, true)), 0, 20, 1, 1));

        mockMvc.perform(get("/clientes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo[0].nome").value("Joana Dias"))
                .andExpect(jsonPath("$.totalElementos").value(1));
    }

    @Test
    void devePassarBuscaFiltroEPaginacaoDaQueryString() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.listar(3L, true, "joa", 1, 5)).thenReturn(new PaginaResponse<>(List.of(), 1, 5, 6, 2));

        mockMvc.perform(get("/clientes")
                        .param("ativo", "true").param("busca", "joa").param("pagina", "1").param("tamanho", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(1));

        verify(service).listar(3L, true, "joa", 1, 5);
    }

    @Test
    void deveRetornar400QuandoOFiltroDeAtivoNaoEBooleano() throws Exception {
        mockMvc.perform(get("/clientes").param("ativo", "talvez"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        verifyNoInteractions(service);
    }

    @Test
    void deveBuscarPeloIdNaEmpresaDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.buscar(3L, 8L))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", "joana@email.com", 20L, true));

        mockMvc.perform(get("/clientes/8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(20))
                .andExpect(jsonPath("$.email").value("joana@email.com"));
    }

    @Test
    void deveRetornar400QuandoOIdNaoEUmNumero() throws Exception {
        mockMvc.perform(get("/clientes/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        verifyNoInteractions(service);
    }

    @Test
    void deveRetornar404ComCodigoProprioQuandoOClienteNaoExisteNaEmpresa() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.ADMIN));
        when(service.buscar(3L, 77L)).thenThrow(RecursoNaoEncontradoException.cliente());

        mockMvc.perform(get("/clientes/77"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("CLIENTE_NAO_ENCONTRADO"));
    }

    @Test
    void deveAtualizarAFichaDaEmpresaDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.atualizar(3L, 8L, new ClienteRequest("Joana Dias", "(11) 98765-4321", null, null)))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", null, null, true));

        mockMvc.perform(put("/clientes/8").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(8));
    }

    @Test
    void deveRetornar409QuandoOEmailJaEstaEmUso() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.cadastrar(3L, new ClienteRequest("Joana Dias", "(11) 98765-4321", null, null)))
                .thenThrow(ConflitoException.emailDeClienteEmUso());

        mockMvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("EMAIL_DE_CLIENTE_EM_USO"));
    }

    @Test
    void deveRetornar400QuandoOServiceRecusaOTelefone() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.cadastrar(3L, new ClienteRequest("Joana Dias", "12345", null, null)))
                .thenThrow(new ParametroInvalidoException("Telefone inválido."));

        mockMvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana Dias\",\"telefone\":\"12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));
    }

    @Test
    void deveListarOsCamposInvalidos() throws Exception {
        mockMvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros[*].campo", hasItems("nome", "telefone")));

        verifyNoInteractions(service);
    }

    @Test
    void deveRecusarNomeEmBrancoEmailMalFormadoENomeGrande() throws Exception {
        for (String corpo : new String[] {
                "{\"nome\":\"   \",\"telefone\":\"11987654321\"}",
                "{\"nome\":\"Joana\",\"telefone\":\"   \"}",
                "{\"nome\":\"Joana\",\"telefone\":\"11987654321\",\"email\":\"isto-nao-e-email\"}",
                "{\"nome\":\"" + "a".repeat(101) + "\",\"telefone\":\"11987654321\"}"}) {
            mockMvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        }

        verifyNoInteractions(service);
    }

    @Test
    void deveAceitarEmailEmBrancoComoSemEmail() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(1L, 3L, Papel.RECEPCAO));
        when(service.cadastrar(3L, new ClienteRequest("Joana", "11987654321", "", null)))
                .thenReturn(new ClienteResponse(8L, "Joana", "11987654321", null, null, true));

        mockMvc.perform(post("/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Joana\",\"telefone\":\"11987654321\",\"email\":\"\"}"))
                .andExpect(status().isCreated());
    }

    // ---------- /clientes/me ----------

    @Test
    void deveDevolverAFichaDoUsuarioDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(20L, 3L, Papel.CLIENTE));
        when(service.meuPerfil(3L, 20L))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", "joana@email.com", 20L, true));

        mockMvc.perform(get("/clientes/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(8))
                .andExpect(jsonPath("$.usuarioId").value(20));
    }

    @Test
    void deveAtualizarSoAFichaDoUsuarioDoToken() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(20L, 3L, Papel.CLIENTE));
        when(service.atualizarMeuPerfil(3L, 20L, new PerfilDoClienteRequest("Joana Dias", "(11) 98765-4321")))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", "joana@email.com", 20L, true));

        mockMvc.perform(put("/clientes/me").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Joana Dias"));
    }

    @Test
    void deveValidarOCorpoDoProprioPerfil() throws Exception {
        mockMvc.perform(put("/clientes/me").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[*].campo", hasItems("nome", "telefone")));

        verifyNoInteractions(service);
    }

    @Test
    void naoDeveConfundirMeComUmId() throws Exception {
        when(sessao.usuario()).thenReturn(new UsuarioLogado(20L, 3L, Papel.CLIENTE));
        when(service.meuPerfil(3L, 20L))
                .thenReturn(new ClienteResponse(8L, "Joana Dias", "11987654321", null, 20L, true));

        mockMvc.perform(get("/clientes/me")).andExpect(status().isOk());

        // /clientes/me nunca cai no /clientes/{id}: o service de busca por id não é chamado
        verify(service, never()).buscar(any(), any());
    }
}
