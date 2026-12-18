package com.matheus.agendapro.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;

class SenhasTest {

    @Test
    void deveAceitarSenhaDeAte72Bytes() {
        assertThat(Senhas.cabeNoBcrypt("a".repeat(72))).isTrue();
        assertThatCode(() -> Senhas.validarTamanho("a".repeat(72))).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarSenhaComMaisDe72Bytes() {
        assertThat(Senhas.cabeNoBcrypt("a".repeat(73))).isFalse();
        assertThatThrownBy(() -> Senhas.validarTamanho("a".repeat(73)))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("72");
    }

    @Test
    void deveContarBytesEmVezDeCaracteres() {
        // 40 caracteres, 80 bytes em UTF-8
        assertThat(Senhas.cabeNoBcrypt("é".repeat(40))).isFalse();
        assertThat(Senhas.cabeNoBcrypt("é".repeat(36))).isTrue();
    }
}
