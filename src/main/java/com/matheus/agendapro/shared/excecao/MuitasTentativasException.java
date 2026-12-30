package com.matheus.agendapro.shared.excecao;

import java.time.Duration;

public class MuitasTentativasException extends RuntimeException {

    private final Duration espera;

    public MuitasTentativasException(Duration espera) {
        super("Muitas tentativas seguidas. Espere %d min e tente de novo.".formatted(espera.plusSeconds(59).toMinutes()));
        this.espera = espera;
    }

    public Duration getEspera() {
        return espera;
    }
}
