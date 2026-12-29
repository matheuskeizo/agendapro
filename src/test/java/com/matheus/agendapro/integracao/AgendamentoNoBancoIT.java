package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** As garantias que moram no banco, conferidas com SQL direto: valem mesmo que a aplicação erre. */
class AgendamentoNoBancoIT extends IntegracaoBase {

    private Long empresa;
    private Long profissional;
    private Long servico;
    private Long cliente;

    @BeforeEach
    void montarEmpresa() throws Exception {
        String admin = cadastrarEmpresaEEntrar("studio-aurora", "ana@email.com");
        empresa = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = 'studio-aurora'", Long.class);
        profissional = cadastrarProfissional(admin, "Bia Lima", null);
        servico = cadastrarServico(admin, "Corte", 30, "40");
        cliente = cadastrarCliente(admin, "Joana Dias", "11987654321", null);
    }

    @Test
    void oBancoRecusaDoisAgendamentosSobrepostos() {
        inserir(cliente, "10:00", "10:30", "AGENDADO");

        assertThatThrownBy(() -> inserir(cliente, "10:15", "10:45", "AGENDADO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ex_agendamento_sem_sobreposicao");
    }

    @Test
    void oBancoAceitaAgendamentosQueEncostam() {
        inserir(cliente, "10:00", "10:30", "AGENDADO");
        inserir(cliente, "10:30", "11:00", "AGENDADO");

        assertThat(contar("SELECT count(*) FROM agendamento")).isEqualTo(2);
    }

    @Test
    void oBancoIgnoraOsCancelados() {
        inserir(cliente, "10:00", "10:30", "CANCELADO");
        inserir(cliente, "10:00", "10:30", "AGENDADO");

        assertThat(contar("SELECT count(*) FROM agendamento")).isEqualTo(2);
    }

    @Test
    void oBancoRecusaClienteDeOutraEmpresa() throws Exception {
        String outroAdmin = cadastrarEmpresaEEntrar("studio-luna", "lia@email.com");
        Long clienteDaOutra = cadastrarCliente(outroAdmin, "Marta Reis", "21987654321", null);

        assertThatThrownBy(() -> inserir(clienteDaOutra, "10:00", "10:30", "AGENDADO"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_agendamento_cliente");
    }

    private void inserir(Long clienteId, String inicio, String fim, String status) {
        jdbc.update("""
                INSERT INTO agendamento
                    (empresa_id, profissional_id, cliente_id, servico_id, inicio, fim, preco, status, criado_em)
                VALUES (?, ?, ?, ?, ?::timestamptz, ?::timestamptz, 40, ?, now())
                """, empresa, profissional, clienteId, servico,
                "2027-01-04T" + inicio + ":00-03:00", "2027-01-04T" + fim + ":00-03:00", status);
    }
}
