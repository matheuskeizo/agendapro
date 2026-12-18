package com.matheus.agendapro.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.matheus.agendapro.usuario.model.Papel;

class SessaoAtualTest {

    private final SessaoAtual sessao = new SessaoAtual();

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deveLerUsuarioEmpresaEPapelDoToken() {
        autenticarCom(jwt("7", 3L, "ADMIN"));

        assertThat(sessao.usuario()).isEqualTo(new UsuarioLogado(7L, 3L, Papel.ADMIN));
    }

    @Test
    void deveAceitarEmpresaComoQualquerTipoDeNumero() {
        autenticarCom(jwt("7", 3, "PROFISSIONAL"));

        assertThat(sessao.usuario().empresaId()).isEqualTo(3L);
    }

    @Test
    void deveFalharSemNinguemAutenticado() {
        assertThatThrownBy(sessao::usuario).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void deveFalharQuandoOPrincipalNaoEUmJwt() {
        SecurityContextHolder.getContext()
                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated("alguem", "x", List.of()));

        assertThatThrownBy(sessao::usuario).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void deveFalharQuandoOTokenNaoTrazAEmpresa() {
        autenticarCom(Jwt.withTokenValue("t").header("alg", "HS256").subject("7").claim("papel", "ADMIN").build());

        assertThatThrownBy(sessao::usuario).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void deveFalharQuandoOTokenNaoTrazOPapel() {
        autenticarCom(Jwt.withTokenValue("t").header("alg", "HS256").subject("7").claim("empresa", 3L).build());

        assertThatThrownBy(sessao::usuario).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void deveFalharComPapelQueNaoExiste() {
        autenticarCom(jwt("7", 3L, "SUPER_ADMIN"));

        assertThatThrownBy(sessao::usuario).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void deveFalharQuandoOSubjectNaoEUmNumero() {
        autenticarCom(jwt("abc", 3L, "ADMIN"));

        assertThatThrownBy(sessao::usuario).isInstanceOf(BadCredentialsException.class);
    }

    private static Jwt jwt(String subject, Number empresa, String papel) {
        return Jwt.withTokenValue("t")
                .header("alg", "HS256")
                .subject(subject)
                .claim("empresa", empresa)
                .claim("papel", papel)
                .build();
    }

    private static void autenticarCom(Jwt jwt) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
