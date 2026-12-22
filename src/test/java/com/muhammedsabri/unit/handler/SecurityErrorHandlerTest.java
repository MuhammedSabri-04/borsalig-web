// P-5.9 – Güvenlik zincirindeki hataların ApiError formatı
package com.muhammedsabri.unit.handler;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.servlet.mvc.method.annotation.ExceptionHandlerExceptionResolver;

import com.jayway.jsonpath.JsonPath;
import com.muhammedsabri.handler.GlobalExceptionHandler;
import com.muhammedsabri.handler.SecurityErrorHandler;

// Uygulama context'i ve Docker yok. Resolver sahte değil: hatanın gerçekten GlobalExceptionHandler'a ulaştığı görülür.
class SecurityErrorHandlerTest {

	private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/orders");
	private final MockHttpServletResponse response = new MockHttpServletResponse();

	private SecurityErrorHandler handler;

	@BeforeEach
	void setUp() {
		StaticApplicationContext context = new StaticApplicationContext();
		context.registerBean(GlobalExceptionHandler.class, () -> new GlobalExceptionHandler(Clock.systemUTC()));

		ExceptionHandlerExceptionResolver resolver = new ExceptionHandlerExceptionResolver();
		resolver.setApplicationContext(context);
		resolver.setMessageConverters(List.of(new JacksonJsonHttpMessageConverter()));
		resolver.afterPropertiesSet();

		handler = new SecurityErrorHandler(resolver);
	}

	@Test
	@DisplayName("NFR-API-02 tokensız istek 401 alır ve gövde ApiError'dır")
	void tokensizIstek401VeApiError() throws java.lang.Exception {
		handler.commence(request, response, new InsufficientAuthenticationException("token yok"));

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(this.<Integer>read("$.status")).isEqualTo(401);
		assertThat(this.<String>read("$.exception.code")).isEqualTo("1005");
		assertThat(this.<String>read("$.exception.path")).isEqualTo("/api/v1/orders");
	}

	@Test
	@DisplayName("NFR-API-02 yetkisiz istek 403 alır ve gövde ApiError'dır")
	void yetkisizIstek403VeApiError() throws java.lang.Exception {
		handler.handle(request, response, new AccessDeniedException("yetki yok"));

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(this.<Integer>read("$.status")).isEqualTo(403);
		assertThat(this.<String>read("$.exception.code")).isEqualTo("1006");
	}

	@Test
	@DisplayName("FR-AUTH-11 filtre hesabın pasif olduğunu bıraktıysa 401 cevabı bunu söyler")
	void pasifHesap401Ve1007() throws java.lang.Exception {
		request.setAttribute(SecurityErrorHandler.AUTH_ERROR_ATTRIBUTE, new DisabledException("pasif"));

		handler.commence(request, response, new InsufficientAuthenticationException("token yok"));

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(this.<String>read("$.exception.code")).isEqualTo("1007");
		assertThat(this.<String>read("$.exception.message")).isEqualTo("Hesabınız pasif");
	}

	@Test
	@DisplayName("NFR-API-02 istemci JSON istemese de tokensız istek ApiError gövdeli 401 alır")
	void jsonIstemeyenIstemci401() throws java.lang.Exception {
		request.addHeader("Accept", "text/plain");

		handler.commence(request, response, new InsufficientAuthenticationException("token yok"));

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentType()).startsWith("application/json");
		assertThat(this.<String>read("$.exception.code")).isEqualTo("1005");
	}

	@Test
	@DisplayName("NFR-API-02 istemci JSON istemese de yetkisiz istek ApiError gövdeli 403 alır")
	void jsonIstemeyenIstemci403() throws java.lang.Exception {
		request.addHeader("Accept", "text/plain");

		handler.handle(request, response, new AccessDeniedException("yetki yok"));

		assertThat(response.getStatus()).isEqualTo(403);
		assertThat(response.getContentType()).startsWith("application/json");
		assertThat(this.<String>read("$.exception.code")).isEqualTo("1006");
	}

	@Test
	@DisplayName("NFR-API-02 hata cevabı yazılamasa da güvenlik hatası 200 olmaz")
	void cevapYazilamazsaKodKorunur() throws java.lang.Exception {
		SecurityErrorHandler caresiz = new SecurityErrorHandler((istek, cevap, controller, hata) -> null);

		caresiz.commence(request, response, new InsufficientAuthenticationException("token yok"));
		assertThat(response.getStatus()).isEqualTo(401);

		MockHttpServletResponse denied = new MockHttpServletResponse();
		caresiz.handle(request, denied, new AccessDeniedException("yetki yok"));
		assertThat(denied.getStatus()).isEqualTo(403);
	}

	private <T> T read(String path) throws java.lang.Exception {
		return JsonPath.read(response.getContentAsString(StandardCharsets.UTF_8), path);
	}
}
