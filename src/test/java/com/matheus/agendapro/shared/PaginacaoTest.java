package com.matheus.agendapro.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.matheus.agendapro.shared.excecao.ParametroInvalidoException;

class PaginacaoTest {

    @Test
    void deveAceitarOsLimitesValidos() {
        assertThatCode(() -> Paginacao.validar(0, 1)).doesNotThrowAnyException();
        assertThatCode(() -> Paginacao.validar(50, Paginacao.TAMANHO_MAXIMO)).doesNotThrowAnyException();
    }

    @Test
    void deveRecusarPaginaNegativa() {
        assertThatThrownBy(() -> Paginacao.validar(-1, 20))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("pagina");
    }

    @Test
    void deveRecusarTamanhoForaDoIntervalo() {
        assertThatThrownBy(() -> Paginacao.validar(0, 0))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("tamanho");
        assertThatThrownBy(() -> Paginacao.validar(0, Paginacao.TAMANHO_MAXIMO + 1))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("100");
    }

    @Test
    void deveMontarOPedidoComAOrdenacaoInformada() {
        PageRequest pedido = Paginacao.solicitar(2, 10, Sort.by("nome", "id"));

        assertThat(pedido.getPageNumber()).isEqualTo(2);
        assertThat(pedido.getPageSize()).isEqualTo(10);
        assertThat(pedido.getSort()).isEqualTo(Sort.by("nome", "id"));
    }

    @Test
    void deveValidarAntesDeMontarOPedido() {
        assertThatThrownBy(() -> Paginacao.solicitar(-1, 10, Sort.unsorted()))
                .isInstanceOf(ParametroInvalidoException.class);
    }
}
