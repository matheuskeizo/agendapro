package com.matheus.agendapro.auditoria.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Junta em uma frase o que mudou em um cadastro. Vazia, não há o que registrar. */
public final class Mudancas {

    private final List<String> partes = new ArrayList<>();

    /** Diz só que o campo mudou, sem os valores: é o que serve para dados pessoais. */
    public Mudancas campo(String nome, Object antes, Object depois) {
        return se(!Objects.equals(antes, depois), nome);
    }

    public Mudancas ativo(boolean antes, boolean depois) {
        return se(antes != depois, depois ? "reativado" : "desativado");
    }

    public Mudancas se(boolean mudou, String texto) {
        if (mudou) {
            partes.add(texto);
        }
        return this;
    }

    public boolean vazia() {
        return partes.isEmpty();
    }

    @Override
    public String toString() {
        return String.join(", ", partes);
    }
}
