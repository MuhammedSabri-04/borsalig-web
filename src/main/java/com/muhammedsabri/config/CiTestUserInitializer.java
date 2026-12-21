// P-4.5 – ci profilinde her rolden hazır test kullanıcısı
package com.muhammedsabri.config;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;

// Sadece ci profilinde çalışır (AI ajanı bu kullanıcılarla API'yi dener). Canlıda bu bean hiç oluşmaz.
// Şifreler ortam değişkeninden geldiği için V2__seed.sql'e değil buraya yazıldı (NFR-TST-06).
@Component
@Profile("ci")
public class CiTestUserInitializer implements ApplicationRunner {

	// Kayıttaki kişisel portföy bakiyesiyle aynı (FR-PRT-01, S12).
	static final BigDecimal PERSONAL_BALANCE = new BigDecimal("100000.00");

	// İki yatırımcı: biri diğerinin portföyüne erişmeyi denesin diye (INV-07).
	static final List<TestUser> USERS = List.of(
			new TestUser("admin@borsalig.test", "Test Admin", RoleName.ADMIN),
			new TestUser("manager@borsalig.test", "Test Yönetici", RoleName.MARKET_MANAGER),
			new TestUser("investor1@borsalig.test", "Test Yatırımcı 1", RoleName.INVESTOR),
			new TestUser("investor2@borsalig.test", "Test Yatırımcı 2", RoleName.INVESTOR),
			new TestUser("viewer@borsalig.test", "Test İzleyici", RoleName.VIEWER));

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PortfolioRepository portfolioRepository;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;
	private final String password;

	public CiTestUserInitializer(UserRepository userRepository, RoleRepository roleRepository,
			PortfolioRepository portfolioRepository, PasswordEncoder passwordEncoder, Clock clock,
			@Value("${test-users.password}") String password) {
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.portfolioRepository = portfolioRepository;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.password = password;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		for (TestUser testUser : USERS) {
			// İdempotent: aynı veritabanıyla ikinci açılışta kullanıcı tekrar oluşmaz.
			if (userRepository.existsByEmail(testUser.email())) {
				continue;
			}
			Role role = roleRepository.findByName(testUser.role())
					.orElseThrow(() -> new IllegalStateException("Seed'de rol yok: " + testUser.role()));

			User user = new User();
			user.setEmail(testUser.email());
			user.setPasswordHash(passwordEncoder.encode(password));
			user.setDisplayName(testUser.displayName());
			user.setRole(role);
			user.setCreatedAt(LocalDateTime.now(clock));
			userRepository.save(user);

			Portfolio portfolio = new Portfolio();
			portfolio.setUser(user);
			portfolio.setCashBalance(PERSONAL_BALANCE);
			portfolio.setStartingBalance(PERSONAL_BALANCE);
			portfolioRepository.save(portfolio);
		}
	}

	record TestUser(String email, String displayName, RoleName role) {
	}
}
