package com.matheus.agendapro.auth.service;

import java.time.Clock;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.dto.TokenResponse;
import com.matheus.agendapro.config.JwtProperties;
import com.matheus.agendapro.usuario.model.Usuario;

@Service
public class TokenService {

    private final JwtEncoder codificador;
    private final JwtProperties propriedades;
    private final Clock relogio;

    public TokenService(JwtEncoder codificador, JwtProperties propriedades, Clock relogio) {
        this.codificador = codificador;
        this.propriedades = propriedades;
        this.relogio = relogio;
    }

    /** O token leva o id do usuário no sub e, em claims próprios, a empresa e o papel. */
    public TokenResponse emitir(Usuario usuario) {
        Instant emitidoEm = relogio.instant();
        Instant expiraEm = emitidoEm.plus(propriedades.expiracao());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(propriedades.emissor())
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(emitidoEm)
                .expiresAt(expiraEm)
                .claim(SessaoAtual.CLAIM_EMPRESA, usuario.getEmpresaId())
                .claim(SessaoAtual.CLAIM_PAPEL, usuario.getPapel().name())
                .claim(SessaoAtual.CLAIM_VERSAO, usuario.getVersaoDaSessao())
                .build();
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = codificador.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
        return new TokenResponse(TokenResponse.TIPO_BEARER, token, propriedades.expiracao().toSeconds());
    }
}
