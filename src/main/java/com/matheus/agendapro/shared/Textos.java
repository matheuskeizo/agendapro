package com.matheus.agendapro.shared;

import java.util.Locale;

public final class Textos {

    private Textos() {
    }

    /** E-mail e código de empresa são guardados e comparados em minúsculas e sem espaços nas pontas. */
    public static String normalizar(String texto) {
        return texto.strip().toLowerCase(Locale.ROOT);
    }
}
