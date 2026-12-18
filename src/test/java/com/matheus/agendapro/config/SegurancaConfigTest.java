package com.matheus.agendapro.config;

import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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
    void devePermitirCadastroDeEmpresaELoginSemToken() throws Exception {
        mockMvc.perform(post("/empresas")).andExpect(status().isOk());
        mockMvc.perform(post("/auth/login")).andExpect(status().isOk());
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

    @Configuration
    @EnableWebMvc
    @Import({SegurancaConfig.class, ErrosDeSeguranca.class})
    static class Configuracao {

        @Bean
        JwtProperties jwtProperties() {
            return PROPRIEDADES;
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

        @GetMapping({"/actuator/health", "/actuator/info", "/actuator/env", "/empresas", "/auth/login",
                "/qualquer-coisa", "/usuarios", "/usuarios/1"})
        String ok() {
            return "ok";
        }

        @PostMapping("/usuarios")
        String criarUsuario() {
            return "ok";
        }

        @GetMapping("/me")
        String me(Principal principal) {
            return "usuario-" + principal.getName();
        }
    }
}
