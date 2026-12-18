package com.matheus.agendapro.auth.service;

import static com.matheus.agendapro.ModelosDeTeste.usuario;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.config.JwtProperties;
import com.matheus.agendapro.usuario.model.Papel;
import com.matheus.agendapro.usuario.model.Usuario;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

class TokenServiceTest {

    private static final String SEGREDO = "segredo-de-teste-com-mais-de-32-bytes!!";
    private static final String OUTRO_SEGREDO = "outro-segredo-de-teste-com-mais-de-32-bytes";

    private final JwtProperties propriedades = new JwtProperties(SEGREDO, Duration.ofHours(1), "agendapro");
    private final Usuario usuario = usuario(42L, 7L, "ana@email.com", "hash", Papel.RECEPCAO);

    @Test
    void deveEmitirTokenValidoComSubjectEmissorEExpiracao() {
        TokenResponse resposta = servico(propriedades, Clock.systemUTC()).emitir(usuario);

        Jwt jwt = decodificador(SEGREDO, "agendapro").decode(resposta.token());

        assertThat(resposta.tipo()).isEqualTo("Bearer");
        assertThat(resposta.expiraEmSegundos()).isEqualTo(3600);
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("agendapro");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void deveLevarAEmpresaEOPapelDoUsuarioNoToken() {
        Jwt jwt = decodificador(SEGREDO, "agendapro")
                .decode(servico(propriedades, Clock.systemUTC()).emitir(usuario).token());

        assertThat(((Number) jwt.getClaim("empresa")).longValue()).isEqualTo(7L);
        assertThat(jwt.getClaimAsString("papel")).isEqualTo("RECEPCAO");
    }

    @Test
    void naoDeveLevarSenhaNemEmailNoToken() {
        Jwt jwt = decodificador(SEGREDO, "agendapro")
                .decode(servico(propriedades, Clock.systemUTC()).emitir(usuario).token());

        assertThat(jwt.getClaims()).doesNotContainKeys("email", "senha", "senhaHash", "senha_hash");
    }

    @Test
    void deveRejeitarTokenExpirado() {
        Clock duasHorasAtras = Clock.fixed(Instant.now().minus(2, ChronoUnit.HOURS), ZoneOffset.UTC);
        String token = servico(propriedades, duasHorasAtras).emitir(usuario).token();

        assertThatThrownBy(() -> decodificador(SEGREDO, "agendapro").decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void deveRejeitarTokenAssinadoComOutraChave() {
        JwtProperties outraChave = new JwtProperties(OUTRO_SEGREDO, Duration.ofHours(1), "agendapro");
        String token = servico(outraChave, Clock.systemUTC()).emitir(usuario).token();

        assertThatThrownBy(() -> decodificador(SEGREDO, "agendapro").decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void deveRejeitarTokenDeOutroEmissor() {
        JwtProperties outroEmissor = new JwtProperties(SEGREDO, Duration.ofHours(1), "outro-sistema");
        String token = servico(outroEmissor, Clock.systemUTC()).emitir(usuario).token();

        assertThatThrownBy(() -> decodificador(SEGREDO, "agendapro").decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void deveRejeitarTokenAdulterado() {
        String token = servico(propriedades, Clock.systemUTC()).emitir(usuario).token();
        String adulterado = token.substring(0, token.length() - 4) + "AAAA";

        assertThatThrownBy(() -> decodificador(SEGREDO, "agendapro").decode(adulterado))
                .isInstanceOf(JwtException.class);
    }

    private TokenService servico(JwtProperties props, Clock relogio) {
        JwtEncoder codificador = new NimbusJwtEncoder(new ImmutableSecret<>(props.chave()));
        return new TokenService(codificador, props, relogio);
    }

    private JwtDecoder decodificador(String segredo, String emissor) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder
                .withSecretKey(new JwtProperties(segredo, Duration.ofHours(1), emissor).chave())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(emissor));
        return decodificador;
    }
}
