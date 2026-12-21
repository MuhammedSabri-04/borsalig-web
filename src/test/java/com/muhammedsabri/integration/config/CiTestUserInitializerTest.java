// P-4.6 – ci profilinde test kullanıcılarının oluştuğu
package com.muhammedsabri.integration.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.config.CiTestUserInitializer;
import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestcontainersConfiguration;

// ci profili açıkken uygulama ayağa kalkınca initializer bir kez çalışmış olur.
// Şifre gerçek ortamda TEST_USER_PASSWORD'dan gelir; testte sahte bir değer verilir.
@Tag("integration")
@ActiveProfiles({ "test", "ci" })
@TestPropertySource(properties = "test-users.password=test-sifresi-123")
@Import(TestcontainersConfiguration.class)
@SpringBootTest(classes = BorsaligWebApplication.class)
@Transactional
class CiTestUserInitializerTest {

	@Autowired
	private CiTestUserInitializer initializer;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private PortfolioRepository portfolioRepository;
	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	@DisplayName("NFR-TST-06 ci profilinde her rolden test kullanıcısı ve 100.000 nakitli kişisel portföyü oluşur")
	void testUsersCreated() {
		assertThat(userRepository.count()).isEqualTo(5);

		assertRole("admin@borsalig.test", RoleName.ADMIN);
		assertRole("manager@borsalig.test", RoleName.MARKET_MANAGER);
		assertRole("investor1@borsalig.test", RoleName.INVESTOR);
		assertRole("investor2@borsalig.test", RoleName.INVESTOR);
		assertRole("viewer@borsalig.test", RoleName.VIEWER);

		for (User user : userRepository.findAll()) {
			assertThat(user.getPasswordHash()).startsWith("$2");
			assertThat(passwordEncoder.matches("test-sifresi-123", user.getPasswordHash())).isTrue();
			assertThat(user.isActive()).isTrue();

			Portfolio personal = portfolioRepository.findByUserIdAndLeagueIsNull(user.getId()).orElseThrow();
			assertThat(personal.getCashBalance()).isEqualByComparingTo("100000.00");
			assertThat(personal.getStartingBalance()).isEqualByComparingTo("100000.00");
			assertThat(personal.getReservedCash()).isEqualByComparingTo("0");
		}
		assertThat(portfolioRepository.count()).isEqualTo(5);
	}

	@Test
	@DisplayName("NFR-TST-06 initializer ikinci kez çalışınca kullanıcılar tekrar oluşmaz")
	void idempotent() throws Exception {
		initializer.run(null);

		assertThat(userRepository.count()).isEqualTo(5);
		assertThat(portfolioRepository.count()).isEqualTo(5);
	}

	private void assertRole(String email, RoleName role) {
		assertThat(userRepository.findByEmail(email).orElseThrow().getRole().getName()).isEqualTo(role);
	}
}
