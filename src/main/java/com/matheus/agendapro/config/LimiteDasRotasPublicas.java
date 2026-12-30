package com.matheus.agendapro.config;

import java.util.Map;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.matheus.agendapro.auth.service.LimiteDeTentativas;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Quem chama as rotas sem login só se identifica pelo endereço de rede. O limite do login é folgado porque um
 * salão inteiro costuma sair pelo mesmo endereço; o limite por conta fica no AuthService.
 */
@Configuration
public class LimiteDasRotasPublicas implements WebMvcConfigurer {

    private static final Map<String, Integer> LIMITES = Map.of(
            "/auth/login", 100, "/auth/cadastro", 20, "/empresas", 20, "/demonstracao", 30,
            "/auth/esqueci-a-senha", 20, "/auth/nova-senha", 20);

    private final LimiteDeTentativas limite;

    public LimiteDasRotasPublicas(LimiteDeTentativas limite) {
        this.limite = limite;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        LIMITES.forEach((rota, vezes) -> registro.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest pedido, HttpServletResponse resposta, Object destino) {
                limite.contar("ip:" + pedido.getRemoteAddr() + ":" + rota, vezes);
                return true;
            }
        }).addPathPatterns(rota));
    }
}
