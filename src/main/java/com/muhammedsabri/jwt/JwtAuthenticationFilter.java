// P-5.3 – Her istekte token'ı okuyup kullanıcıyı tanıyan filtre
package com.muhammedsabri.jwt;

import java.io.IOException;
import java.util.Optional;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.muhammedsabri.handler.SecurityErrorHandler;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

// Filtre cevap yazmaz ve isteği kesmez, sadece "bu kim?" sorusuna cevap arar. Adres korumalıysa 401'i zincirin
// sonunda SecurityErrorHandler verir. Böylece süresi dolmuş token'la gelen kullanıcı yine /auth/login'e ulaşabilir.
//
// @Component YOK, SecurityConfig oluşturur: bean olsaydı Spring Boot onu ikinci kez servlet filtresi olarak kaydederdi.
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER = "Bearer ";

	private final JwtService jwtService;
	private final UserRepository userRepository;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);

		if (header != null && header.startsWith(BEARER)) {
			try {
				signIn(findUser(header.substring(BEARER.length())));
			} catch (AuthenticationException e) {
				// Neden (geçersiz token / pasif hesap) istekte bırakılır, 401 gerekirse cevapta kullanılır.
				request.setAttribute(SecurityErrorHandler.AUTH_ERROR_ATTRIBUTE, e);
			}
		}

		chain.doFilter(request, response);
	}

	// Kullanıcı ve yetkileri HER istekte veritabanından okunur: yetki değişikliği, pasifleştirme ve silme
	// elindeki token'ın süresi dolmadan etkili olur (FR-ROLE-04, FR-AUTH-11).
	private User findUser(String token) {
		Optional<Long> userId = jwtService.parseUserId(token);
		User user = userId.flatMap(userRepository::findWithRoleById)
				.orElseThrow(() -> new BadCredentialsException("Token geçersiz veya kullanıcı yok"));

		if (!user.isEnabled()) {
			throw new DisabledException("Hesap pasif");
		}
		return user;
	}

	private void signIn(User user) {
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(
				UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
		SecurityContextHolder.setContext(context);
	}
}
