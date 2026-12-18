package com.matheus.agendapro.shared;

/** Descobre qual restrição do banco foi violada, pelo nome que o PostgreSQL coloca na mensagem de erro. */
public final class Restricoes {

    private Restricoes() {
    }

    public static boolean violou(Throwable erro, String nomeDaRestricao) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            String mensagem = causa.getMessage();
            if (mensagem != null && mensagem.contains(nomeDaRestricao)) {
                return true;
            }
        }
        return false;
    }
}
