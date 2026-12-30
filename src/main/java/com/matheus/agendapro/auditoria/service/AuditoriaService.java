package com.matheus.agendapro.auditoria.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.matheus.agendapro.auditoria.dto.RegistroResponse;
import com.matheus.agendapro.auth.SessaoAtual;
import com.matheus.agendapro.auth.UsuarioLogado;
import com.matheus.agendapro.empresa.repository.EmpresaRepository;
import com.matheus.agendapro.shared.Paginacao;
import com.matheus.agendapro.shared.dto.PaginaResponse;
import com.matheus.agendapro.shared.excecao.RecursoNaoEncontradoException;

/**
 * O histórico de quem fez o quê. As frases não levam telefone, e-mail nem motivo de folga: o histórico não se
 * apaga, então não pode virar uma segunda cópia dos dados pessoais.
 */
@Service
public class AuditoriaService {

    private static final Locale BRASIL = Locale.of("pt", "BR");
    private static final DateTimeFormatter DIA_E_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    // position em vez de LIKE: % e _ digitados na busca valem como letras comuns
    private static final String FILTRO = """
            FROM auditoria a JOIN usuario u ON u.id = a.usuario_id
            WHERE a.empresa_id = :empresaId
              AND (position(lower(:busca) IN lower(a.descricao)) > 0 OR position(lower(:busca) IN lower(u.nome)) > 0)
            """;

    private final JdbcClient banco;
    private final SessaoAtual sessao;
    private final EmpresaRepository empresas;
    private final Clock relogio;

    public AuditoriaService(JdbcClient banco, SessaoAtual sessao, EmpresaRepository empresas, Clock relogio) {
        this.banco = banco;
        this.sessao = sessao;
        this.empresas = empresas;
        this.relogio = relogio;
    }

    /** Exige a transação de quem chama: se a mudança for desfeita, a linha do histórico some junto. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(String descricao) {
        UsuarioLogado quem = sessao.usuario();
        registrar(quem.empresaId(), quem.id(), descricao);
    }

    /** Para o que acontece sem login, como criar a senha nova pelo link do e-mail. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Long empresaId, Long usuarioId, String descricao) {
        banco.sql("INSERT INTO auditoria (empresa_id, usuario_id, descricao, em) VALUES (:empresaId, :usuarioId, :descricao, :em)")
                .param("empresaId", empresaId)
                .param("usuarioId", usuarioId)
                .param("descricao", descricao)
                .param("em", relogio.instant().atOffset(ZoneOffset.UTC))
                .update();
    }

    /** Dia e hora como a empresa vê no relógio dela. */
    public String hora(Instant instante) {
        ZoneId fuso = ZoneId.of(empresas.findById(sessao.usuario().empresaId())
                .orElseThrow(RecursoNaoEncontradoException::empresa).getFusoHorario());
        return DIA_E_HORA.format(instante.atZone(fuso));
    }

    public static String reais(BigDecimal valor) {
        return "R$ " + String.format(BRASIL, "%,.2f", valor);
    }

    /** Do mais novo para o mais antigo. A busca olha a frase e o nome de quem fez. */
    @Transactional(readOnly = true)
    public PaginaResponse<RegistroResponse> listar(Long empresaId, String busca, int pagina, int tamanho) {
        PageRequest pedido = Paginacao.solicitar(pagina, tamanho, Sort.unsorted());
        String termo = busca.strip();
        List<RegistroResponse> linhas = banco
                .sql("SELECT a.id, a.em, u.nome, a.descricao " + FILTRO + " ORDER BY a.id DESC LIMIT :limite OFFSET :salto")
                .param("empresaId", empresaId).param("busca", termo)
                .param("limite", tamanho).param("salto", pedido.getOffset())
                .query((linha, numero) -> new RegistroResponse(linha.getLong("id"),
                        linha.getTimestamp("em").toInstant(), linha.getString("nome"), linha.getString("descricao")))
                .list();
        long total = banco.sql("SELECT count(*) " + FILTRO)
                .param("empresaId", empresaId).param("busca", termo).query(Long.class).single();
        return PaginaResponse.de(new PageImpl<>(linhas, pedido, total));
    }
}
