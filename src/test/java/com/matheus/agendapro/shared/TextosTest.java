package com.matheus.agendapro.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextosTest {

    @Test
    void deveTirarEspacosDasPontasEPassarParaMinusculas() {
        assertThat(Textos.normalizar("  Ana@Email.COM ")).isEqualTo("ana@email.com");
        assertThat(Textos.normalizar("STUDIO-Aurora")).isEqualTo("studio-aurora");
    }

    @Test
    void naoDeveMexerNoQueJaEstaNormalizado() {
        assertThat(Textos.normalizar("ana@email.com")).isEqualTo("ana@email.com");
    }
}
