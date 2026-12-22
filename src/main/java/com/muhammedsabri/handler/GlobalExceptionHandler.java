// P-1.3 – Hata yapısı, P-5.1 – alan bazlı validasyon listesi ve pasif hesap
package com.muhammedsabri.handler;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;

import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// Bu pakette "Exception" bizim sınıfımızdır (handler/Exception.java), Java'nınkini gölgeler.
// Java'nın sınıfı gerektiğinde java.lang.Exception olarak tam adıyla yazılır.
@Slf4j
@ControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final Clock clock;

    // İş kuralı hataları: HTTP durum kodu MessageType'tan gelir (404, 409, 422 ...).
    @ExceptionHandler(value = { BaseException.class })
    public ResponseEntity<ApiError<String>> handleBaseException(BaseException exception, WebRequest request) {

        MessageType type = exception.getMessageType();
        return build(type, exception.getMessage(), request);
    }

    // @Valid hataları: [{field, message}] listesi, hatalı her alan için tek satır (NFR-API-05).
    // Aynı alanda birden fazla hata varsa mesajlar birleşir.
    @ExceptionHandler(value = { MethodArgumentNotValidException.class })
    public ResponseEntity<ApiError<List<ApiFieldError>>> handleValidation(MethodArgumentNotValidException exception,
            WebRequest request) {

        Map<String, String> messages = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> messages.merge(error.getField(), String.valueOf(error.getDefaultMessage()),
                        (first, second) -> first + ", " + second));

        List<ApiFieldError> fieldErrors = messages.entrySet().stream()
                .map(entry -> new ApiFieldError(entry.getKey(), entry.getValue()))
                .toList();

        return build(MessageType.VALIDATION_ERROR, fieldErrors, request);
    }

    @ExceptionHandler(value = { HttpMessageNotReadableException.class })
    public ResponseEntity<ApiError<String>> handleUnreadable(HttpMessageNotReadableException exception,
            WebRequest request) {

        return build(MessageType.VALIDATION_ERROR, "İstek gövdesi okunamadı", request);
    }

    // 401 ve 403 ayrı ele alınır: aşağıdaki genel handler bunları da yakalayıp 500'e çevirirdi.
    // @PreAuthorize reddi (AuthorizationDeniedException) AccessDeniedException'ın alt sınıfıdır.
    @ExceptionHandler(value = { AccessDeniedException.class })
    public ResponseEntity<ApiError<String>> handleAccessDenied(AccessDeniedException exception, WebRequest request) {

        return build(MessageType.FORBIDDEN, MessageType.FORBIDDEN.getMessage(), request);
    }

    // Spring en özel türü seçer: DisabledException buraya, diğer kimlik hataları aşağıdakine gider.
    @ExceptionHandler(value = { DisabledException.class })
    public ResponseEntity<ApiError<String>> handleDisabled(DisabledException exception, WebRequest request) {

        return build(MessageType.ACCOUNT_DISABLED, MessageType.ACCOUNT_DISABLED.getMessage(), request);
    }

    @ExceptionHandler(value = { AuthenticationException.class })
    public ResponseEntity<ApiError<String>> handleAuthentication(AuthenticationException exception,
            WebRequest request) {

        return build(MessageType.UNAUTHORIZED, MessageType.UNAUTHORIZED.getMessage(), request);
    }

    // Her şeyi yakalayan son handler. Spring'in kendi hataları (405, 415, olmayan adres 404 ...)
    // ErrorResponse arayüzünü taşır: onların durum kodu korunur, yoksa hepsi 500'e dönerdi.
    @ExceptionHandler(value = { java.lang.Exception.class })
    public ResponseEntity<ApiError<String>> handleUnexpected(java.lang.Exception exception, WebRequest request) {

        if (exception instanceof ErrorResponse errorResponse) {
            int status = errorResponse.getStatusCode().value();
            MessageType type = status == 404 ? MessageType.NO_RECORD_EXIST
                    : status == 400 ? MessageType.VALIDATION_ERROR : MessageType.GENERAL_EXCEPTION;
            return build(status, type.getCode(), errorResponse.getBody().getDetail(), request);
        }

        // İç hata mesajı dışarı verilmez (bilgi sızıntısı), sadece loga yazılır.
        log.error("Beklenmeyen hata", exception);
        return build(MessageType.GENERAL_EXCEPTION, MessageType.GENERAL_EXCEPTION.getMessage(), request);
    }

    private String getHostName() {

        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            log.warn("Host adı alınamadı: {}", e.getMessage());
        }
        return null;
    }

    private <E> ResponseEntity<ApiError<E>> build(MessageType type, E message, WebRequest request) {

        return build(type.getStatus().value(), type.getCode(), message, request);
    }

    private <E> ResponseEntity<ApiError<E>> build(int status, String code, E message, WebRequest request) {

        ApiError<E> apiError = new ApiError<>();
        apiError.setStatus(status);

        Exception<E> exception = new Exception<>();
        exception.setCreateTime(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        exception.setHostName(getHostName());
        exception.setPath(request.getDescription(false).substring(4));
        exception.setCode(code);
        exception.setMessage(message);

        apiError.setException(exception);

        return ResponseEntity.status(HttpStatus.valueOf(status)).body(apiError);
    }

}
