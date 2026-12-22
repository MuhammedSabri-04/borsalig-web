// P-5.9 – JWT filtresi
package com.muhammedsabri.unit.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.muhammedsabri.handler.SecurityErrorHandler;
import com.muhammedsabri.jwt.JwtAuthenticationFilter;
import com.muhammedsabri.jwt.JwtService;
import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

	@Mock
	private JwtService jwtService;
	@Mock
	private UserRepository userRepository;

	private JwtAuthenticationFilter filter;

	@BeforeEach
	void setUp() {
		filter = new JwtAuthenticationFilter(jwtService, userRepository);
	}

	@AfterEach
	void clearContext() {
		SecurityContextHolder.clearContext();
	}

	@Test
	@DisplayName("FR-AUTH-08 Authorization başlığı yoksa istek olduğu gibi geçer, kimlik oluşmaz")
	void baslikYoksaGecer() throws Exception {
		MockHttpServletRequest request = send(null);

		assertThat(currentAuthentication()).isNull();
		assertThat(authError(request)).isNull();
		verifyNoInteractions(jwtService, userRepository);
	}

	@Test
	@DisplayName("FR-AUTH-08 Bearer olmayan başlık yok sayılır")
	void bearerDegilseGecer() throws Exception {
		MockHttpServletRequest request = send("Basic YWxpOjEyMw==");

		assertThat(currentAuthentication()).isNull();
		assertThat(authError(request)).isNull();
		verifyNoInteractions(jwtService, userRepository);
	}

	@Test
	@DisplayName("FR-AUTH-09 geçersiz token'da kimlik oluşmaz, neden istekte bırakılır, veritabanına gidilmez")
	void gecersizToken() throws Exception {
		when(jwtService.parseUserId("bozuk")).thenReturn(Optional.empty());

		MockHttpServletRequest request = send("Bearer bozuk");

		assertThat(currentAuthentication()).isNull();
		assertThat(authError(request)).isInstanceOf(BadCredentialsException.class);
		verifyNoInteractions(userRepository);
	}

	@Test
	@DisplayName("FR-AUTH-11 silinen kullanıcının token'ı geçersiz sayılır")
	void silinenKullanici() throws Exception {
		when(jwtService.parseUserId("token")).thenReturn(Optional.of(7L));
		when(userRepository.findWithRoleById(7L)).thenReturn(Optional.empty());

		MockHttpServletRequest request = send("Bearer token");

		assertThat(currentAuthentication()).isNull();
		assertThat(authError(request)).isInstanceOf(BadCredentialsException.class);
	}

	@Test
	@DisplayName("FR-AUTH-11 pasif kullanıcının token'ında neden 'hesap pasif' olarak bırakılır")
	void pasifKullanici() throws Exception {
		User user = investor("ORDER_CREATE");
		user.setActive(false);
		when(jwtService.parseUserId("token")).thenReturn(Optional.of(7L));
		when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(user));

		MockHttpServletRequest request = send("Bearer token");

		assertThat(currentAuthentication()).isNull();
		assertThat(authError(request)).isInstanceOf(DisabledException.class);
	}

	@Test
	@DisplayName("FR-ROLE-04 yetkiler her istekte yeniden okunur: rolden çıkarılan yetki aynı token'da görünmez")
	void yetkilerHerIstekteOkunur() throws Exception {
		User before = investor("ORDER_CREATE", "PORTFOLIO_READ");
		User after = investor("PORTFOLIO_READ");
		when(jwtService.parseUserId("token")).thenReturn(Optional.of(7L));
		when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(before), Optional.of(after));

		send("Bearer token");
		assertThat(currentAuthentication().getPrincipal()).isSameAs(before);
		assertThat(currentAuthentication().isAuthenticated()).isTrue();
		assertThat(currentAuthentication().getAuthorities()).extracting(GrantedAuthority::getAuthority)
				.containsExactlyInAnyOrder("ROLE_INVESTOR", "ORDER_CREATE", "PORTFOLIO_READ");

		SecurityContextHolder.clearContext();
		send("Bearer token");
		assertThat(currentAuthentication().getAuthorities()).extracting(GrantedAuthority::getAuthority)
				.containsExactlyInAnyOrder("ROLE_INVESTOR", "PORTFOLIO_READ");
	}

	// Filtre hiçbir durumda isteği kesmez ve cevap yazmaz: bu iki kural her testte denetlenir.
	private MockHttpServletRequest send(String authorization) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/users/me");
		if (authorization != null) {
			request.addHeader("Authorization", authorization);
		}
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request, response, chain);

		assertThat(chain.getRequest()).as("zincir devam etti").isNotNull();
		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(response.getContentAsString()).isEmpty();
		return request;
	}

	private static Authentication currentAuthentication() {
		return SecurityContextHolder.getContext().getAuthentication();
	}

	private static Object authError(MockHttpServletRequest request) {
		return request.getAttribute(SecurityErrorHandler.AUTH_ERROR_ATTRIBUTE);
	}

	private static User investor(String... permissionCodes) {
		Role role = new Role();
		role.setName(RoleName.INVESTOR);
		for (String code : permissionCodes) {
			Permission permission = new Permission();
			permission.setCode(code);
			role.getPermissions().add(permission);
		}
		User user = new User();
		user.setId(7L);
		user.setRole(role);
		return user;
	}
}
