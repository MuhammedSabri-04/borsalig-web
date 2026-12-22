// P-5.9 – Kullanıcı servisi kuralları
package com.muhammedsabri.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.muhammedsabri.dto.DtoPasswordIU;
import com.muhammedsabri.dto.DtoProfileIU;
import com.muhammedsabri.dto.DtoUser;
import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.impl.UserServiceImpl;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

	private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 21, 10, 0);

	@Mock
	private UserRepository userRepository;
	@Mock
	private RoleRepository roleRepository;
	@Mock
	private PortfolioRepository portfolioRepository;

	// Gerçek BCrypt. 4 en düşük maliyet: canlıdaki 10 ile kural aynı, test hızlı.
	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

	private final Role investorRole = role(RoleName.INVESTOR);

	private UserServiceImpl userService;

	@BeforeEach
	void setUp() {
		Clock clock = Clock.fixed(NOW.atZone(ISTANBUL).toInstant(), ISTANBUL);
		userService = new UserServiceImpl(userRepository, roleRepository, portfolioRepository, passwordEncoder, clock);
	}

	@Test
	@DisplayName("FR-AUTH-01 / NFR-SEC-01 kullanıcı aktif oluşur, e-posta küçülür, şifre BCrypt hash'i olarak saklanır")
	void kullaniciOlusur() {
		when(roleRepository.findByName(RoleName.INVESTOR)).thenReturn(Optional.of(investorRole));

		User user = userService.createUser("Ali@X.com", "sifre-1234", "  Ali Veli ", RoleName.INVESTOR);

		assertThat(user.getEmail()).isEqualTo("ali@x.com");
		assertThat(user.getDisplayName()).isEqualTo("Ali Veli");
		assertThat(user.getRole()).isSameAs(investorRole);
		assertThat(user.isActive()).isTrue();
		assertThat(user.getCreatedAt()).isEqualTo(NOW);
		assertThat(user.getPasswordHash()).startsWith("$2").isNotEqualTo("sifre-1234");
		assertThat(passwordEncoder.matches("sifre-1234", user.getPasswordHash())).isTrue();
		verify(userRepository).saveAndFlush(user);
	}

	@Test
	@DisplayName("FR-PRT-01 kullanıcıyla birlikte 100.000,00 nakitli, ligsiz tek portföy açılır")
	void kisiselPortfoyAcilir() {
		when(roleRepository.findByName(RoleName.INVESTOR)).thenReturn(Optional.of(investorRole));

		User user = userService.createUser("ali@x.com", "sifre-1234", "Ali", RoleName.INVESTOR);

		ArgumentCaptor<Portfolio> saved = ArgumentCaptor.forClass(Portfolio.class);
		verify(portfolioRepository).save(saved.capture());
		Portfolio portfolio = saved.getValue();
		assertThat(portfolio.getUser()).isSameAs(user);
		assertThat(portfolio.getLeague()).isNull();
		assertThat(portfolio.getCashBalance()).isEqualTo("100000.00");
		assertThat(portfolio.getStartingBalance()).isEqualTo("100000.00");
		assertThat(portfolio.getReservedCash()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("FR-AUTH-03 Ali@x.com, ali@x.com kayıtlıyken reddedilir ve hiçbir şey kaydedilmez")
	void kayitliEposta() {
		when(userRepository.existsByEmail("ali@x.com")).thenReturn(true);

		assertError(() -> userService.createUser("Ali@x.com", "sifre-1234", "Ali", RoleName.INVESTOR),
				MessageType.CONFLICT);

		verify(userRepository, never()).saveAndFlush(any());
		verify(portfolioRepository, never()).save(any());
	}

	@Test
	@DisplayName("FR-AUTH-03 veritabanının unique ihlali de CONFLICT olur, portföy açılmaz")
	void uniqueIhlali() {
		when(roleRepository.findByName(RoleName.INVESTOR)).thenReturn(Optional.of(investorRole));
		when(userRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_users_email"));

		assertError(() -> userService.createUser("ali@x.com", "sifre-1234", "Ali", RoleName.INVESTOR),
				MessageType.CONFLICT);

		verify(portfolioRepository, never()).save(any());
	}

	@Test
	@DisplayName("FR-AUTH-12 silinmiş kullanıcının bilgisi istenirse NO_RECORD_EXIST döner")
	void silinmisKullanici() {
		when(userRepository.findWithRoleById(7L)).thenReturn(Optional.empty());

		assertError(() -> userService.getMe(7L), MessageType.NO_RECORD_EXIST);
	}

	@Test
	@DisplayName("FR-AUTH-13 sadece görünen ad değişir, baştaki ve sondaki boşluk atılır")
	void profilGuncelleme() {
		User user = existingUser("eski-sifre");

		DtoUser dto = userService.updateProfile(7L, new DtoProfileIU(" Yeni Ad "));

		assertThat(user.getDisplayName()).isEqualTo("Yeni Ad");
		assertThat(dto).isEqualTo(new DtoUser(7L, "ali@x.com", "Yeni Ad", RoleName.INVESTOR, List.of()));
	}

	@Test
	@DisplayName("FR-AUTH-14 eski şifre doğruysa yeni şifre geçerli olur, eskisi geçersizleşir")
	void sifreDegisir() {
		User user = existingUser("eski-sifre");

		userService.changePassword(7L, new DtoPasswordIU("eski-sifre", "yeni-sifre"));

		assertThat(passwordEncoder.matches("yeni-sifre", user.getPasswordHash())).isTrue();
		assertThat(passwordEncoder.matches("eski-sifre", user.getPasswordHash())).isFalse();
	}

	@Test
	@DisplayName("FR-AUTH-14 eski şifre yanlışsa BUSINESS_RULE (422) döner ve hash değişmez")
	void eskiSifreYanlis() {
		User user = existingUser("eski-sifre");
		String hash = user.getPasswordHash();

		assertError(() -> userService.changePassword(7L, new DtoPasswordIU("yanlis", "yeni-sifre")),
				MessageType.BUSINESS_RULE);

		assertThat(user.getPasswordHash()).isEqualTo(hash);
	}

	private User existingUser(String password) {
		User user = new User();
		user.setId(7L);
		user.setEmail("ali@x.com");
		user.setDisplayName("Ali");
		user.setRole(investorRole);
		user.setPasswordHash(passwordEncoder.encode(password));
		when(userRepository.findWithRoleById(7L)).thenReturn(Optional.of(user));
		return user;
	}

	private static Role role(RoleName name) {
		Role role = new Role();
		role.setName(name);
		return role;
	}

	private static void assertError(ThrowingCallable call, MessageType expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(BaseException.class,
				e -> assertThat(e.getMessageType()).isEqualTo(expected));
	}
}
