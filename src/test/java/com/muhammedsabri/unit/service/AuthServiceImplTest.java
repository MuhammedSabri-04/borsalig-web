// P-5.9 – Kayıt ve giriş kuralları
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.muhammedsabri.dto.DtoAuth;
import com.muhammedsabri.dto.DtoLoginIU;
import com.muhammedsabri.dto.DtoRegisterIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.jwt.JwtService;
import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IUserService;
import com.muhammedsabri.service.impl.AuthServiceImpl;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime LOGIN = LocalDateTime.of(2026, 12, 21, 10, 0);
	private static final LocalDateTime EXPIRY = LocalDateTime.of(2026, 12, 22, 10, 0);
	private static final String PASSWORD = "dogru-sifre";

	@Mock
	private IUserService userService;
	@Mock
	private UserRepository userRepository;

	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

	// Sadece bu testte geçerli, gerçek bir secret değil.
	private final JwtService jwtService = new JwtService("unit-test-icin-sahte-secret-0123456789",
			Clock.fixed(LOGIN.atZone(ISTANBUL).toInstant(), ISTANBUL));

	private AuthServiceImpl authService;

	@BeforeEach
	void setUp() {
		authService = new AuthServiceImpl(userService, userRepository, passwordEncoder, jwtService);
	}

	@Test
	@DisplayName("FR-AUTH-01 / FR-AUTH-02 kayıt her zaman INVESTOR rolüyle yapılır ve giriş cevabı döner")
	void kayit() {
		when(userService.createUser("ali@x.com", PASSWORD, "Ali", RoleName.INVESTOR)).thenReturn(user(true));

		DtoAuth auth = authService.register(new DtoRegisterIU("ali@x.com", PASSWORD, "Ali"));

		verify(userService).createUser("ali@x.com", PASSWORD, "Ali", RoleName.INVESTOR);
		assertLoginResponse(auth);
	}

	@Test
	@DisplayName("FR-AUTH-05 doğru şifreyle 24 saatlik token ve kullanıcı bilgisi döner; FR-AUTH-03 e-posta küçülür")
	void dogruGiris() {
		when(userRepository.findWithRoleByEmail("ali@x.com")).thenReturn(Optional.of(user(true)));

		assertLoginResponse(authService.login(new DtoLoginIU("ALI@X.com", PASSWORD)));
	}

	@Test
	@DisplayName("FR-AUTH-06 yanlış şifre ile kayıtsız e-postanın hatası aynıdır")
	void yanlisSifreVeKayitsizEposta() {
		when(userRepository.findWithRoleByEmail("ali@x.com")).thenReturn(Optional.of(user(true)));
		when(userRepository.findWithRoleByEmail("yok@x.com")).thenReturn(Optional.empty());

		BaseException wrongPassword = loginError("ali@x.com", "yanlis-sifre");
		BaseException unknownEmail = loginError("yok@x.com", PASSWORD);

		assertThat(wrongPassword.getMessageType()).isEqualTo(MessageType.INVALID_CREDENTIALS);
		assertThat(unknownEmail.getMessageType()).isEqualTo(MessageType.INVALID_CREDENTIALS);
		assertThat(unknownEmail.getMessage()).isEqualTo(wrongPassword.getMessage());
	}

	@Test
	@DisplayName("FR-AUTH-07 pasif hesap doğru şifreyle ACCOUNT_DISABLED alır, yanlış şifreyle pasif olduğunu öğrenemez")
	void pasifHesap() {
		when(userRepository.findWithRoleByEmail("ali@x.com")).thenReturn(Optional.of(user(false)));

		assertThat(loginError("ali@x.com", PASSWORD).getMessageType()).isEqualTo(MessageType.ACCOUNT_DISABLED);
		assertThat(loginError("ali@x.com", "yanlis-sifre").getMessageType())
				.isEqualTo(MessageType.INVALID_CREDENTIALS);
	}

	private void assertLoginResponse(DtoAuth auth) {
		assertThat(jwtService.parseUserId(auth.token())).contains(7L);
		assertThat(auth.expiresAt()).isEqualTo(EXPIRY);
		assertThat(auth.user()).isEqualTo(
				new DtoUser(7L, "ali@x.com", "Ali", RoleName.INVESTOR, List.of("ALERT_MANAGE", "ORDER_CREATE")));
	}

	private BaseException loginError(String email, String password) {
		return catchThrowableOfType(BaseException.class, () -> authService.login(new DtoLoginIU(email, password)));
	}

	private User user(boolean active) {
		Role role = new Role();
		role.setName(RoleName.INVESTOR);
		role.getPermissions().add(permission("ORDER_CREATE"));
		role.getPermissions().add(permission("ALERT_MANAGE"));

		User user = new User();
		user.setId(7L);
		user.setEmail("ali@x.com");
		user.setDisplayName("Ali");
		user.setPasswordHash(passwordEncoder.encode(PASSWORD));
		user.setRole(role);
		user.setActive(active);
		return user;
	}

	private static Permission permission(String code) {
		Permission permission = new Permission();
		permission.setCode(code);
		return permission;
	}
}
