package com.matheus.agendapro.shared.excecao;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class TratadorGlobalDeExcecoes extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(TratadorGlobalDeExcecoes.class);

    @ExceptionHandler(ParametroInvalidoException.class)
    public ProblemDetail tratar(ParametroInvalidoException e) {
        return problema(HttpStatus.BAD_REQUEST, "PARAMETRO_INVALIDO", "Parâmetro inválido", e.getMessage());
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ProblemDetail tratar(CredenciaisInvalidasException e) {
        return problema(HttpStatus.UNAUTHORIZED, "CREDENCIAIS_INVALIDAS", "Credenciais inválidas", e.getMessage());
    }

    @ExceptionHandler(LinkDeSenhaInvalidoException.class)
    public ProblemDetail tratar(LinkDeSenhaInvalidoException e) {
        return problema(HttpStatus.BAD_REQUEST, "LINK_DE_SENHA_INVALIDO", "Link inválido", e.getMessage());
    }

    @ExceptionHandler(MuitasTentativasException.class)
    public ResponseEntity<ProblemDetail> tratar(MuitasTentativasException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getEspera().toSeconds() + 1))
                .body(problema(HttpStatus.TOO_MANY_REQUESTS, "MUITAS_TENTATIVAS", "Muitas tentativas", e.getMessage()));
    }

    @ExceptionHandler(EmailJaCadastradoException.class)
    public ProblemDetail tratar(EmailJaCadastradoException e) {
        return problema(HttpStatus.CONFLICT, "EMAIL_JA_CADASTRADO", "E-mail já cadastrado", e.getMessage());
    }

    @ExceptionHandler(CodigoDeEmpresaEmUsoException.class)
    public ProblemDetail tratar(CodigoDeEmpresaEmUsoException e) {
        return problema(HttpStatus.CONFLICT, "CODIGO_DE_EMPRESA_EM_USO", "Código de empresa em uso", e.getMessage());
    }

    @ExceptionHandler(UsuarioNaoEncontradoException.class)
    public ProblemDetail tratar(UsuarioNaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "USUARIO_NAO_ENCONTRADO", "Usuário não encontrado", e.getMessage());
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail tratar(RecursoNaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, e.getCodigo(), e.getTitulo(), e.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    public ProblemDetail tratar(ConflitoException e) {
        return problema(HttpStatus.CONFLICT, e.getCodigo(), e.getTitulo(), e.getMessage());
    }

    // sem estes dois, o handler genérico lá embaixo transformaria 401 e 403 lançados dentro do controller em 500
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail tratar(AuthenticationException e) {
        return problema(HttpStatus.UNAUTHORIZED, "NAO_AUTENTICADO", "Não autenticado",
                "Token ausente, inválido ou expirado. Faça login em /auth/login.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail tratar(AccessDeniedException e) {
        return problema(HttpStatus.FORBIDDEN, "ACESSO_NEGADO", "Acesso negado",
                "Você não tem permissão para acessar este recurso.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "DADOS_INVALIDOS", "Dados inválidos",
                "Um ou mais campos da requisição são inválidos.");
        List<Map<String, String>> erros = e.getBindingResult().getFieldErrors().stream()
                .map(erro -> Map.of(
                        "campo", erro.getField(),
                        "mensagem", Objects.requireNonNullElse(erro.getDefaultMessage(), "valor inválido")))
                .toList();
        problema.setProperty("erros", erros);
        return handleExceptionInternal(e, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    // id da URL ou parâmetro com tipo errado (/servicos/abc, ?ativo=talvez)
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "PARAMETRO_INVALIDO", "Parâmetro inválido",
                "O valor informado para '%s' tem formato inválido.".formatted(e.getPropertyName()));
        return handleExceptionInternal(e, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "PARAMETRO_INVALIDO", "Parâmetro inválido",
                "O parâmetro '%s' é obrigatório.".formatted(e.getParameterName()));
        return handleExceptionInternal(e, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "CORPO_INVALIDO", "Corpo da requisição inválido",
                "O corpo da requisição está ausente, malformado ou contém valores de formato inválido.");
        return handleExceptionInternal(e, problema, headers, HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail tratarInesperado(Exception e) {
        log.error("Erro inesperado", e);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO", "Erro interno",
                "Ocorreu um erro inesperado. Tente novamente mais tarde.");
    }

    private ProblemDetail problema(HttpStatusCode status, String codigo, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        problema.setProperty("timestamp", Instant.now());
        return problema;
    }
}
