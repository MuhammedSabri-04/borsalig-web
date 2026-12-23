// P-1.3 – Hata yapısı, P-5.1 – alan bazlı validasyon listesi ve pasif hesap, P-6.1 – servis alan hatası, P-7.1 – eşzamanlı değişiklik
package com.muhammedsabri.handler;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.FieldValidationException;
import com.muhammedsabri.exception.MessageType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// Bu pakette "Exception" bizim sınıfımızdır (handler/Exception.java), Java'nınkini gölgeler.
// Java'nın sınıfı gerektiğinde java.lang.Exception olarak tam adıyla yazılır.
@Slf4j
@ControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String INVALID_VALUE = "Geçersiz değer";
    private static final String CONCURRENT_CHANGE = "Bu kayıt aynı anda başka bir işlemle değişti, lütfen tekrar deneyin";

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
                .forEach(error -> messages.merge(error.getField(), fieldMessage(error),
                        (first, second) -> first + ", " + second));

        List<ApiFieldError> fieldErrors = messages.entrySet().stream()
                .map(entry -> new ApiFieldError(entry.getKey(), entry.getValue()))
                .toList();

        return build(MessageType.VALIDATION_ERROR, fieldErrors, request);
    }

    // Sorgu parametresi record ile alınınca tip hatası da (page=abc) buraya düşer ve Spring'in İngilizce metnini taşır.
    private static String fieldMessage(FieldError error) {
        return error.isBindingFailure() ? INVALID_VALUE : String.valueOf(error.getDefaultMessage());
    }

    // Serviste bulunan alan hatası (FieldValidationException): cevap @Valid hatasıyla aynı biçimdedir.
    @ExceptionHandler(value = { FieldValidationException.class })
    public ResponseEntity<ApiError<List<ApiFieldError>>> handleFieldValidation(FieldValidationException exception,
            WebRequest request) {

        return build(MessageType.VALIDATION_ERROR,
                List.of(new ApiFieldError(exception.getField(), exception.getMessage())), request);
    }

    // Aynı portföye aynı anda gelen iki emirden kaybeden (FR-TRD-19). Üst sınıf yakalanır: @Version çakışması da
    // veritabanının karşılıklı kilitlenmeyi (deadlock) çözmek için iptal ettiği işlem de bunun alt sınıfıdır.
    @ExceptionHandler(value = { ConcurrencyFailureException.class })
    public ResponseEntity<ApiError<String>> handleConcurrentChange(ConcurrencyFailureException exception,
            WebRequest request) {

        return build(MessageType.CONFLICT, CONCURRENT_CHANGE, request);
    }

    @ExceptionHandler(value = { HttpMessageNotReadableException.class })
    public ResponseEntity<ApiError<String>> handleUnreadable(HttpMessageNotReadableException exception,
            WebRequest request) {

        return build(MessageType.VALIDATION_ERROR, "İstek gövdesi okunamadı", request);
    }

    // Adreste veya sorguda yanlış tip (ör. /instruments/abc). Ayrı ele alınmazsa aşağıdaki genel handler 500 döner.
    @ExceptionHandler(value = { MethodArgumentTypeMismatchException.class })
    public ResponseEntity<ApiError<List<ApiFieldError>>> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, WebRequest request) {

        return build(MessageType.VALIDATION_ERROR, List.of(new ApiFieldError(exception.getName(), INVALID_VALUE)),
                request);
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
            return build(status, type.getCode(), frameworkMessage(status), request);
        }

        // İç hata mesajı dışarı verilmez (bilgi sızıntısı), sadece loga yazılır.
        log.error("Beklenmeyen hata", exception);
        return build(MessageType.GENERAL_EXCEPTION, MessageType.GENERAL_EXCEPTION.getMessage(), request);
    }

    // Spring'in kendi metni İngilizcedir ("Method 'DELETE' is not supported."), cevaba Türkçesi yazılır (NFR-API-08).
    private static String frameworkMessage(int status) {

        return switch (status) {
            case 400 -> MessageType.VALIDATION_ERROR.getMessage();
            case 404 -> "Adres bulunamadı";
            case 405 -> "Bu adres için HTTP metodu desteklenmiyor";
            case 406 -> "İstenen cevap biçimi desteklenmiyor";
            case 415 -> "İstek gövdesi JSON olmalı (Content-Type: application/json)";
            default -> MessageType.GENERAL_EXCEPTION.getMessage();
        };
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

        // Hata her zaman JSON'dur. Yazılmazsa tarayıcının isteğinde (Accept: text/html) Spring gövdeyi üretemez, 401 500'e döner.
        return ResponseEntity.status(HttpStatus.valueOf(status)).contentType(MediaType.APPLICATION_JSON).body(apiError);
    }

}
