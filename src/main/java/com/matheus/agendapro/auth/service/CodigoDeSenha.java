package com.matheus.agendapro.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.config.JwtProperties;
import com.matheus.agendapro.shared.excecao.LinkDeSenhaInvalidoException;
import com.matheus.agendapro.usuario.model.Usuario;

/**
 * O código do link de "esqueci a senha", assinado como o token de login. O emissor é outro, então um não passa
 * pelo outro. Leva a versão da sessão, que muda quando a senha muda: por isso só serve uma vez, sem tabela própria.
 */
@Component
public class CodigoDeSenha {

    private static final Duration VALIDADE = Duration.ofHours(1);

    public record Conteudo(Long usuarioId, Long empresaId, int versaoDaSessao) {
    }

    private final JwtEncoder codificador;
    private final NimbusJwtDecoder decodificador;
    private final String emissor;
    private final Clock relogio;

    public CodigoDeSenha(JwtEncoder codificador, JwtProperties propriedades, Clock relogio) {
        this.codificador = codificador;
        this.emissor = propriedades.emissor() + "-senha";
        this.relogio = relogio;
        this.decodificador = NimbusJwtDecoder.withSecretKey(propriedades.chave()).macAlgorithm(MacAlgorithm.HS256).build();
        this.decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(emissor));
    }

    public String emitir(Usuario usuario) {
        Instant agora = relogio.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(emissor)
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(agora)
                .expiresAt(agora.plus(VALIDADE))
                .claim(SessaoAtual.CLAIM_EMPRESA, usuario.getEmpresaId())
                .claim(SessaoAtual.CLAIM_VERSAO, usuario.getVersaoDaSessao())
                .build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    public Conteudo ler(String codigo) {
        try {
            Jwt jwt = decodificador.decode(codigo);
            return new Conteudo(Long.valueOf(jwt.getSubject()),
                    ((Number) jwt.getClaim(SessaoAtual.CLAIM_EMPRESA)).longValue(),
                    ((Number) jwt.getClaim(SessaoAtual.CLAIM_VERSAO)).intValue());
        } catch (JwtException e) {
            throw new LinkDeSenhaInvalidoException();
        }
    }
}
