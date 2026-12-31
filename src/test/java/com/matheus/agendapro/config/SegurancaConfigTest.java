package com.matheus.agendapro.config;

import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import com.matheus.agendapro.auth.service.TokenService;
import com.matheus.agendapro.usuario.model.Papel;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@SpringJUnitWebConfig(SegurancaConfigTest.Configuracao.class)
class SegurancaConfigTest {

    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-bytes!!";
    private static final JwtProperties PROPRIEDADES = new JwtProperties(SEGREDO, Duration.ofHours(1), "agendapro");

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    // ---------- rotas públicas ----------

    @Test
    void devePermitirCadastroDeEmpresaLoginECadastroDeClienteSemToken() throws Exception {
        mockMvc.perform(post("/empresas")).andExpect(status().isOk());
        mockMvc.perform(post("/auth/login")).andExpect(status().isOk());
        mockMvc.perform(post("/auth/cadastro")).andExpect(status().isOk());
    }

    @Test
    void devePermitirHealthEInfoSemToken() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
    }

    @Test
    void naoDeveLiberarOQueNaoFoiPedidoParaLiberar() throws Exception {
        mockMvc.perform(get("/empresas")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/login")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/cadastro")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/qualquer-coisa")).andExpect(status().isUnauthorized());
    }

    // ---------- sem token ----------

    @Test
    void deveExigirTokenComRespostaJsonPadronizada() throws Exception {
        mockMvc.perform(get("/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void deveExigirTokenAtePeloPostSemCairEmErroDeCsrf() throws Exception {
        mockMvc.perform(post("/usuarios"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    // ---------- com token: quem pode o quê ----------

    @Test
    void deveDeixarQualquerPapelLogadoVerOProprioPerfil() throws Exception {
        for (Papel papel : Papel.values()) {
            mockMvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, bearer(token(papel))))
                    .andExpect(status().isOk())
                    .andExpect(content().string("usuario-7"));
        }
    }

    @Test
    void deveDeixarSoOAdminChegarEmUsuarios() throws Exception {
        mockMvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.ADMIN))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.ADMIN))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/usuarios/1").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.ADMIN))))
                .andExpect(status().isOk());
    }

    @Test
    void deveNegarUsuariosParaTodosOsOutrosPapeisComRespostaJsonPadronizada() throws Exception {
        for (Papel papel : new Papel[] {Papel.PROFISSIONAL, Papel.RECEPCAO, Papel.CLIENTE}) {
            String autorizacao = bearer(token(papel));

            mockMvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, autorizacao))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
            mockMvc.perform(post("/usuarios").header(HttpHeaders.AUTHORIZATION, autorizacao))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/usuarios/1").header(HttpHeaders.AUTHORIZATION, autorizacao))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void naoDeveDarAcessoDeAdminAUmTokenSemPapel() throws Exception {
        String semPapel = tokenSemPapel();

        mockMvc.perform(get("/usuarios").header(HttpHeaders.AUTHORIZATION, bearer(semPapel)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    // ---------- cadastros da agenda: papel x rota x método ----------

    private static final Set<Papel> QUALQUER_PAPEL = EnumSet.allOf(Papel.class);
    private static final Set<Papel> SO_ADMIN = EnumSet.of(Papel.ADMIN);
    private static final Set<Papel> ADMIN_E_PROFISSIONAL = EnumSet.of(Papel.ADMIN, Papel.PROFISSIONAL);
    private static final Set<Papel> EQUIPE = EnumSet.of(Papel.ADMIN, Papel.RECEPCAO, Papel.PROFISSIONAL);
    private static final Set<Papel> ADMIN_E_RECEPCAO = EnumSet.of(Papel.ADMIN, Papel.RECEPCAO);
    private static final Set<Papel> SO_CLIENTE = EnumSet.of(Papel.CLIENTE);

    /**
     * Cada linha: método, caminho e quem pode chegar nele. O que depende do dado fica para o service.
     * Em /clientes, a recepção e o admin cuidam das fichas e o cliente só chega na própria, em /clientes/me.
     */
    private static final Regra[] REGRAS = {
        new Regra("GET", "/servicos", QUALQUER_PAPEL),
        new Regra("GET", "/servicos/1", QUALQUER_PAPEL),
        new Regra("POST", "/servicos", SO_ADMIN),
        new Regra("PUT", "/servicos/1", SO_ADMIN),
        new Regra("DELETE", "/servicos/1", SO_ADMIN),

        new Regra("GET", "/profissionais", QUALQUER_PAPEL),
        new Regra("GET", "/profissionais/1", QUALQUER_PAPEL),
        new Regra("POST", "/profissionais", SO_ADMIN),
        new Regra("PUT", "/profissionais/1", SO_ADMIN),
        new Regra("PUT", "/profissionais/1/servicos", SO_ADMIN),

        new Regra("GET", "/profissionais/1/horarios", QUALQUER_PAPEL),
        new Regra("POST", "/profissionais/1/horarios", ADMIN_E_PROFISSIONAL),
        new Regra("DELETE", "/profissionais/1/horarios/5", ADMIN_E_PROFISSIONAL),

        new Regra("GET", "/profissionais/1/horarios-livres", QUALQUER_PAPEL),

        new Regra("GET", "/profissionais/1/bloqueios", EQUIPE),
        new Regra("POST", "/profissionais/1/bloqueios", ADMIN_E_PROFISSIONAL),
        new Regra("DELETE", "/profissionais/1/bloqueios/5", ADMIN_E_PROFISSIONAL),

        new Regra("GET", "/clientes", ADMIN_E_RECEPCAO),
        new Regra("GET", "/clientes/1", ADMIN_E_RECEPCAO),
        new Regra("POST", "/clientes", ADMIN_E_RECEPCAO),
        new Regra("PUT", "/clientes/1", ADMIN_E_RECEPCAO),
        new Regra("DELETE", "/clientes/1", ADMIN_E_RECEPCAO),
        new Regra("GET", "/clientes/nomes", EQUIPE),
        new Regra("GET", "/clientes/me", SO_CLIENTE),
        new Regra("PUT", "/clientes/me", SO_CLIENTE),

        new Regra("GET", "/espera", SO_CLIENTE),
        new Regra("POST", "/espera", SO_CLIENTE),
        new Regra("DELETE", "/espera/1", SO_CLIENTE),

        new Regra("GET", "/agenda", EQUIPE),
        new Regra("GET", "/painel", SO_ADMIN),
        new Regra("GET", "/auditoria", SO_ADMIN),

        new Regra("GET", "/agendamentos", QUALQUER_PAPEL),
        new Regra("POST", "/agendamentos", QUALQUER_PAPEL),
        new Regra("GET", "/agendamentos/1", QUALQUER_PAPEL),
        new Regra("POST", "/agendamentos/1/cancelar", QUALQUER_PAPEL),
        new Regra("POST", "/agendamentos/1/remarcar", QUALQUER_PAPEL),
        new Regra("POST", "/agendamentos/1/concluir", EQUIPE),
        new Regra("POST", "/agendamentos/1/faltou", EQUIPE),
    };

    @Test
    void deveExigirTokenEmTodasAsRotasDeNegocio() throws Exception {
        for (Regra regra : REGRAS) {
            mockMvc.perform(request(HttpMethod.valueOf(regra.metodo()), regra.caminho()))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void deveDeixarCadaPapelChegarSoNasRotasQueLheCabem() throws Exception {
        for (Regra regra : REGRAS) {
            for (Papel papel : Papel.values()) {
                int esperado = regra.permitidos().contains(papel) ? 200 : 403;

                mockMvc.perform(request(HttpMethod.valueOf(regra.metodo()), regra.caminho())
                                .header(HttpHeaders.AUTHORIZATION, bearer(token(papel))))
                        .andExpect(status().is(esperado));
            }
        }
    }

    @Test
    void deveNegarComRespostaJsonPadronizadaQuandoOPapelNaoPodeEscreverNaAgenda() throws Exception {
        mockMvc.perform(post("/profissionais/1/horarios").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.RECEPCAO))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        mockMvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.CLIENTE))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    @Test
    void naoDeveDarAcessoDeAdminNaAgendaAUmTokenSemPapel() throws Exception {
        String semPapel = bearer(tokenSemPapel());

        mockMvc.perform(post("/servicos").header(HttpHeaders.AUTHORIZATION, semPapel))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/profissionais/1/horarios").header(HttpHeaders.AUTHORIZATION, semPapel))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/profissionais/1/bloqueios").header(HttpHeaders.AUTHORIZATION, semPapel))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveNegarComRespostaJsonPadronizadaQuandoOClienteTentaVerAFichaDeOutros() throws Exception {
        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.CLIENTE))))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        mockMvc.perform(get("/clientes/2").header(HttpHeaders.AUTHORIZATION, bearer(token(Papel.CLIENTE))))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveNegarOMeDoClienteParaQuemNaoECliente() throws Exception {
        for (Papel papel : new Papel[] {Papel.ADMIN, Papel.RECEPCAO, Papel.PROFISSIONAL}) {
            mockMvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, bearer(token(papel))))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        }
    }

    @Test
    void naoDeveDarAcessoAsFichasDeClientesAUmTokenSemPapel() throws Exception {
        String semPapel = bearer(tokenSemPapel());

        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, semPapel))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/clientes/me").header(HttpHeaders.AUTHORIZATION, semPapel))
                .andExpect(status().isForbidden());
    }

    // ---------- tokens ruins ----------

    @Test
    void deveRecusarTokenExpirado() throws Exception {
        Clock duasHorasAtras = Clock.fixed(Instant.now().minus(2, ChronoUnit.HOURS), ZoneOffset.UTC);

        mockMvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION,
                        bearer(token(PROPRIEDADES, duasHorasAtras, Papel.ADMIN))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    @Test
    void deveRecusarTokenAssinadoComOutraChave() throws Exception {
        JwtProperties outraChave = new JwtProperties(
                "outro-segredo-de-teste-com-mais-de-32-bytes", Duration.ofHours(1), "agendapro");

        mockMvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION,
                        bearer(token(outraChave, Clock.systemUTC(), Papel.ADMIN))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    @Test
    void deveRecusarTokenDeOutroEmissor() throws Exception {
        JwtProperties outroEmissor = new JwtProperties(SEGREDO, Duration.ofHours(1), "outro-sistema");

        mockMvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION,
                        bearer(token(outroEmissor, Clock.systemUTC(), Papel.ADMIN))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    @Test
    void deveRecusarTokenMalformado() throws Exception {
        mockMvc.perform(get("/me").header(HttpHeaders.AUTHORIZATION, "Bearer isto-nao-e-um-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    // ---------- apoio ----------

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private static String token(Papel papel) {
        return token(PROPRIEDADES, Clock.systemUTC(), papel);
    }

    private static String token(JwtProperties propriedades, Clock relogio, Papel papel) {
        TokenService tokenService = new TokenService(
                new NimbusJwtEncoder(new ImmutableSecret<>(propriedades.chave())), propriedades, relogio);
        return tokenService.emitir(usuario(7L, 3L, "ana@email.com", "hash", papel)).token();
    }

    /** Token válido (assinatura, emissor e prazo), mas sem o claim "papel". */
    private static String tokenSemPapel() {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("agendapro")
                .subject("7")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(3600))
                .claim("empresa", 3L)
                .build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(PROPRIEDADES.chave()))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private record Regra(String metodo, String caminho, Set<Papel> permitidos) {
    }

    @Configuration
    @EnableWebMvc
    @Import({SegurancaConfig.class, ErrosDeSeguranca.class})
    static class Configuracao {

        @Bean
        JwtProperties jwtProperties() {
            return PROPRIEDADES;
        }

        /** Aqui não há banco: a sessão sempre vale, e quem testa a que caiu é o SegurancaIT. */
        @Bean
        OAuth2TokenValidator<Jwt> sessaoAindaVale() {
            return token -> OAuth2TokenValidatorResult.success();
        }

        @Bean
        ControladorFalso controladorFalso() {
            return new ControladorFalso();
        }
    }

    @RestController
    static class ControladorFalso {

        @PostMapping("/empresas")
        String cadastrarEmpresa() {
            return "ok";
        }

        @PostMapping("/auth/login")
        String login() {
            return "ok";
        }

        @PostMapping("/auth/cadastro")
        String cadastrarCliente() {
            return "ok";
        }

        @GetMapping({"/actuator/health", "/actuator/info", "/actuator/env", "/empresas", "/auth/login",
                "/auth/cadastro", "/qualquer-coisa", "/agenda", "/painel", "/auditoria", "/usuarios", "/usuarios/1"})
        String ok() {
            return "ok";
        }

        @PostMapping("/usuarios")
        String criarUsuario() {
            return "ok";
        }

        @RequestMapping(
                path = {"/servicos", "/servicos/1", "/profissionais", "/profissionais/1", "/profissionais/1/servicos",
                        "/profissionais/1/horarios", "/profissionais/1/horarios/5",
                        "/profissionais/1/horarios-livres", "/profissionais/1/bloqueios",
                        "/profissionais/1/bloqueios/5"},
                method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
        String rotasDaAgenda() {
            return "ok";
        }

        @RequestMapping(
                path = {"/espera", "/espera/1", "/clientes", "/clientes/1", "/clientes/me", "/clientes/nomes"},
                method = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE})
        String rotasDeClientes() {
            return "ok";
        }

        @RequestMapping(
                path = {"/agendamentos", "/agendamentos/1", "/agendamentos/1/cancelar", "/agendamentos/1/remarcar",
                        "/agendamentos/1/concluir", "/agendamentos/1/faltou"},
                method = {RequestMethod.GET, RequestMethod.POST})
        String rotasDeAgendamentos() {
            return "ok";
        }

        @GetMapping("/me")
        String me(Principal principal) {
            return "usuario-" + principal.getName();
        }
    }
}
