package com.matheus.agendapro.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import com.matheus.agendapro.usuario.model.Papel;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@Configuration
@EnableWebSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain filtrosDeSeguranca(HttpSecurity http, ErrosDeSeguranca erros) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.POST, "/empresas", "/auth/login", "/auth/cadastro", "/auth/esqueci-a-senha",
                                "/auth/nova-senha", "/demonstracao")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**", "/actuator/info")
                        .permitAll()
                        // as regras por papel ficam aqui, no filtro, e não em anotações nos controllers
                        .requestMatchers("/usuarios", "/usuarios/**").hasRole(Papel.ADMIN.name())
                        .requestMatchers("/painel", "/auditoria").hasRole(Papel.ADMIN.name())
                        .requestMatchers("/agenda")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.RECEPCAO.name(), Papel.PROFISSIONAL.name())
                        // a primeira regra que combina vale, então as específicas vêm antes das gerais
                        .requestMatchers(HttpMethod.GET, "/servicos", "/servicos/**").authenticated()
                        .requestMatchers("/servicos", "/servicos/**").hasRole(Papel.ADMIN.name())
                        .requestMatchers(HttpMethod.GET, "/profissionais/*/horarios", "/profissionais/*/horarios/**")
                        .authenticated()
                        .requestMatchers("/profissionais/*/horarios", "/profissionais/*/horarios/**")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.PROFISSIONAL.name())
                        .requestMatchers(HttpMethod.GET, "/profissionais/*/bloqueios", "/profissionais/*/bloqueios/**")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.RECEPCAO.name(), Papel.PROFISSIONAL.name())
                        .requestMatchers("/profissionais/*/bloqueios", "/profissionais/*/bloqueios/**")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.PROFISSIONAL.name())
                        .requestMatchers(HttpMethod.GET, "/profissionais", "/profissionais/**").authenticated()
                        .requestMatchers("/profissionais", "/profissionais/**").hasRole(Papel.ADMIN.name())
                        // /clientes/me vem antes: o cliente só enxerga a própria ficha, e as demais são da equipe
                        .requestMatchers("/clientes/me").hasRole(Papel.CLIENTE.name())
                        .requestMatchers(HttpMethod.GET, "/clientes/nomes")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.RECEPCAO.name(), Papel.PROFISSIONAL.name())
                        .requestMatchers("/clientes", "/clientes/**")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.RECEPCAO.name())
                        .requestMatchers("/espera", "/espera/**").hasRole(Papel.CLIENTE.name())
                        // encerrar o atendimento é da equipe; o resto de /agendamentos é de todos e o service filtra
                        .requestMatchers(
                                HttpMethod.POST, "/agendamentos/*/concluir", "/agendamentos/*/faltou")
                        .hasAnyRole(Papel.ADMIN.name(), Papel.RECEPCAO.name(), Papel.PROFISSIONAL.name())
                        .anyRequest().authenticated())
                .exceptionHandling(excecoes -> excecoes
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros))
                .oauth2ResourceServer(recurso -> recurso
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorDeToken()))
                        .authenticationEntryPoint(erros)
                        .accessDeniedHandler(erros))
                .build();
    }

    /** O claim "papel" do token vira a autoridade ROLE_<PAPEL>, que o hasRole(...) confere. */
    private static JwtAuthenticationConverter conversorDeToken() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("papel");
        autoridades.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(autoridades);
        return conversor;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtEncoder jwtEncoder(JwtProperties propriedades) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(propriedades.chave()));
    }

    @Bean
    JwtDecoder jwtDecoder(JwtProperties propriedades, OAuth2TokenValidator<Jwt> sessaoAindaVale) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder
                .withSecretKey(propriedades.chave())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(propriedades.emissor()), sessaoAindaVale));
        return decodificador;
    }
}
