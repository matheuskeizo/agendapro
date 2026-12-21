package com.matheus.agendapro.shared;

import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;

public final class Telefones {

    private Telefones() {
    }

    /**
     * Guarda só os dígitos: "(11) 98765-4321" vira "11987654321". Aceita DDD mais 8 ou 9 dígitos
     * (10 ou 11 no total, padrão brasileiro) e o DDD não começa com zero.
     */
    public static String normalizar(String telefone) {
        String digitos = telefone.replaceAll("\\D", "");
        if (!digitos.matches("[1-9][0-9]{9,10}")) {
            throw new ParametroInvalidoException(
                    "Telefone inválido. Informe o DDD e o número, com 10 ou 11 dígitos (ex.: (11) 98765-4321).");
        }
        return digitos;
    }
}
