package com.matheus.agendapro.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;

class TelefonesTest {

    @Test
    void deveGuardarSoOsDigitosDeUmCelularFormatado() {
        assertThat(Telefones.normalizar("(11) 98765-4321")).isEqualTo("11987654321");
        assertThat(Telefones.normalizar(" 11 9 8765 4321 ")).isEqualTo("11987654321");
    }

    @Test
    void deveAceitarFixoComDezDigitos() {
        assertThat(Telefones.normalizar("(11) 3333-4444")).isEqualTo("1133334444");
    }

    @Test
    void deveManterUmNumeroQueJaEstaSoComDigitos() {
        assertThat(Telefones.normalizar("21987654321")).isEqualTo("21987654321");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "98765-4321",       // sem DDD: 9 dígitos
            "(11) 8765-432",    // 9 dígitos
            "(11) 98765-43210", // 12 dígitos
            "(01) 98765-4321",  // DDD começando com zero
            "abcdefghijk",      // nenhum dígito
            "",                 // vazio
            "   "})
    void deveRecusarTelefoneForaDoPadrao(String telefone) {
        assertThatThrownBy(() -> Telefones.normalizar(telefone))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("Telefone inválido");
    }
}
