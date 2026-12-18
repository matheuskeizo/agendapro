package com.matheus.agendapro.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;

class CadastroDeEmpresaIT extends IntegracaoBase {

    @Test
    void deveCriarAEmpresaEOPrimeiroAdminSemPrecisarDeToken() throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeEmpresa("studio-aurora", "Ana@Email.COM")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.empresa.id").exists())
                .andExpect(jsonPath("$.empresa.codigo").value("studio-aurora"))
                .andExpect(jsonPath("$.empresa.fusoHorario").value("America/Sao_Paulo"))
                .andExpect(jsonPath("$.admin.papel").value("ADMIN"))
                .andExpect(jsonPath("$.admin.email").value("ana@email.com"))
                .andExpect(jsonPath("$.admin.ativo").value(true))
                .andExpect(jsonPath("$.admin.senha").doesNotExist())
                .andExpect(jsonPath("$.admin.senhaHash").doesNotExist());

        assertThat(contar("SELECT count(*) FROM empresa")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM usuario")).isEqualTo(1);
        Long idDaEmpresa = jdbc.queryForObject("SELECT id FROM empresa WHERE codigo = ?", Long.class, "studio-aurora");
        Long empresaDoAdmin = jdbc.queryForObject("SELECT empresa_id FROM usuario", Long.class);
        assertThat(empresaDoAdmin).isEqualTo(idDaEmpresa);
    }

    @Test
    void deveGuardarASenhaSoComoHashBcrypt() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        String hash = jdbc.queryForObject("SELECT senha_hash FROM usuario", String.class);

        assertThat(hash).startsWith("$2").doesNotContain(SENHA_PADRAO);
    }

    @Test
    void deveRecusarCodigoJaEmUsoSemCriarOutroAdmin() throws Exception {
        cadastrarEmpresa("studio-aurora", "ana@email.com");

        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeEmpresa("studio-aurora", "outra@email.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CODIGO_DE_EMPRESA_EM_USO"));

        assertThat(contar("SELECT count(*) FROM empresa")).isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM usuario")).isEqualTo(1);
    }

    @Test
    void deveRecusarCodigoForaDoFormatoSemGravarNada() throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeEmpresa("Studio Aurora", "ana@email.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));

        assertThat(contar("SELECT count(*) FROM empresa")).isZero();
        assertThat(contar("SELECT count(*) FROM usuario")).isZero();
    }

    @Test
    void deveRecusarFusoHorarioQueNaoEUmaRegiaoSemGravarNada() throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content(corpoDeEmpresa("studio-aurora", "ana@email.com")
                                .replace("America/Sao_Paulo", "Marte/Olympus")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PARAMETRO_INVALIDO"));

        assertThat(contar("SELECT count(*) FROM empresa")).isZero();
        assertThat(contar("SELECT count(*) FROM usuario")).isZero();
    }

    @Test
    void deveRecusarDadosInvalidosListandoOsCampos() throws Exception {
        mvc.perform(post("/empresas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nomeEmpresa\":\"\",\"codigo\":\"a\",\"email\":\"nao-e-email\",\"senha\":\"curta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.erros").isNotEmpty());

        assertThat(contar("SELECT count(*) FROM empresa")).isZero();
    }

    @Test
    void oBancoTambemRecusaCodigoEEmailForaDoPadraoMesmoSemPassarPelaApi() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO empresa (codigo, nome, fuso_horario, criada_em) VALUES (?, 'X', 'America/Sao_Paulo', now())",
                "Maiusculo"))
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("INSERT INTO empresa (codigo, nome, fuso_horario, criada_em) VALUES ('ok', 'X', 'America/Sao_Paulo', now())");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO usuario (empresa_id, nome, email, senha_hash, papel, criado_em) "
                        + "SELECT id, 'Ana', 'Ana@Email.com', 'hash', 'ADMIN', now() FROM empresa"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
