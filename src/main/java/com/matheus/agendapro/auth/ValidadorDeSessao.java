package com.matheus.agendapro.auth;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * A assinatura diz que o token foi emitido aqui; esta consulta diz que ele ainda vale. Custa uma busca pela
 * chave primária por requisição, e em troca quem perde o acesso cai na hora, não quando o token vence.
 */
@Component
public class ValidadorDeSessao implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2TokenValidatorResult ENCERRADA = OAuth2TokenValidatorResult.failure(
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "A sessão foi encerrada.", null));

    private final JdbcClient banco;

    public ValidadorDeSessao(JdbcClient banco) {
        this.banco = banco;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        Number versao = token.getClaim(SessaoAtual.CLAIM_VERSAO);
        if (versao == null || token.getSubject() == null) {
            return ENCERRADA;
        }
        boolean vale = banco.sql("SELECT count(*) FROM usuario WHERE id = :id AND ativo AND versao_da_sessao = :versao")
                .param("id", Long.valueOf(token.getSubject()))
                .param("versao", versao.intValue())
                .query(Long.class).single() == 1;
        return vale ? OAuth2TokenValidatorResult.success() : ENCERRADA;
    }
}
