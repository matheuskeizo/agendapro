package com.matheus.agendapro.shared;

import java.nio.charset.StandardCharsets;

import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;

public final class Senhas {

    // o BCrypt só lê os 72 primeiros bytes; o resto seria ignorado sem avisar
    public static final int TAMANHO_MAXIMO_EM_BYTES = 72;

    private Senhas() {
    }

    public static boolean cabeNoBcrypt(String senha) {
        return senha.getBytes(StandardCharsets.UTF_8).length <= TAMANHO_MAXIMO_EM_BYTES;
    }

    public static void validarTamanho(String senha) {
        if (!cabeNoBcrypt(senha)) {
            throw new ParametroInvalidoException(
                    "A senha deve ter no máximo %d bytes.".formatted(TAMANHO_MAXIMO_EM_BYTES));
        }
    }
}
