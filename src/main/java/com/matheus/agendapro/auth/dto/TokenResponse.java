package com.matheus.agendapro.auth.dto;

public record TokenResponse(String tipo, String token, long expiraEmSegundos) {

    public static final String TIPO_BEARER = "Bearer";
}
