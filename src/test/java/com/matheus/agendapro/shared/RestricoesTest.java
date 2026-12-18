package com.matheus.agendapro.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class RestricoesTest {

    @Test
    void deveEncontrarONomeDaRestricaoNaMensagemDaPropriaExcecao() {
        var erro = new DataIntegrityViolationException("violates unique constraint \"uk_servico_empresa_nome\"");

        assertThat(Restricoes.violou(erro, "uk_servico_empresa_nome")).isTrue();
    }

    @Test
    void deveEncontrarONomeDaRestricaoNumaCausaMaisFunda() {
        var raiz = new IllegalStateException("ERROR: conflicting key value violates exclusion constraint "
                + "\"ex_horario_sem_sobreposicao\"");
        var erro = new DataIntegrityViolationException("could not execute statement", new RuntimeException("meio", raiz));

        assertThat(Restricoes.violou(erro, "ex_horario_sem_sobreposicao")).isTrue();
    }

    @Test
    void naoDeveConfundirRestricoesDiferentes() {
        var erro = new DataIntegrityViolationException("violates unique constraint \"uk_profissional_usuario\"");

        assertThat(Restricoes.violou(erro, "uk_servico_empresa_nome")).isFalse();
    }

    @Test
    void deveAguentarCausasSemMensagem() {
        var erro = new RuntimeException(new RuntimeException((String) null));

        assertThat(Restricoes.violou(erro, "qualquer")).isFalse();
    }
}
