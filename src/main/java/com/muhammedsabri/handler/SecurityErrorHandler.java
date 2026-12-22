// P-5.1 – Güvenlik zincirindeki 401 ve 403'ü ApiError formatına çevirir
package com.muhammedsabri.handler;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// Güvenlik filtreleri controller'dan önce çalışır, bu yüzden @ControllerAdvice oradaki hataları görmez.
// Bu sınıf hatayı Spring MVC'nin resolver'ına verir, cevabı yine GlobalExceptionHandler üretir: format tek yerde kalır.
@Component
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

	// JwtAuthenticationFilter 401'in asıl nedenini (ör. hesap pasif) istekte bu adla bırakır.
	public static final String AUTH_ERROR_ATTRIBUTE = SecurityErrorHandler.class.getName() + ".AUTH_ERROR";

	private final HandlerExceptionResolver resolver;

	// Aynı tipte birden fazla bean var, @Qualifier Spring MVC'nin ana resolver'ını seçer.
	public SecurityErrorHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
		this.resolver = resolver;
	}

	// Kimlik yok: 401
	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
			throws IOException {
		boolean hasReason = request.getAttribute(AUTH_ERROR_ATTRIBUTE) instanceof AuthenticationException;
		AuthenticationException reason = hasReason
				? (AuthenticationException) request.getAttribute(AUTH_ERROR_ATTRIBUTE)
				: exception;
		resolve(request, response, reason, HttpServletResponse.SC_UNAUTHORIZED);
	}

	// Kimlik var, yetki yok: 403
	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
			throws IOException {
		resolve(request, response, exception, HttpServletResponse.SC_FORBIDDEN);
	}

	private void resolve(HttpServletRequest request, HttpServletResponse response, RuntimeException exception,
			int fallbackStatus) throws IOException {
		// handler null: istek hiçbir controller'a ulaşmadı.
		boolean resolved = resolver.resolveException(request, response, null, exception) != null;

		// Resolver cevap üretemediyse (ör. istemci JSON kabul etmiyor) cevap 200 olarak kalmasın.
		if (!resolved && !response.isCommitted()) {
			response.sendError(fallbackStatus);
		}
	}
}
