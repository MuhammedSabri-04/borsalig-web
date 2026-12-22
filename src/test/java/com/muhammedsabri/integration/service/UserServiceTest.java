// P-5.10 – Aynı anda gelen iki kaydın gerçek PostgreSQL'deki sonucu
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.muhammedsabri.exception.BaseException;
import com.muhammedsabri.exception.MessageType;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.RoleRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IUserService;
import com.muhammedsabri.service.impl.UserServiceImpl;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestData;
import com.muhammedsabri.support.TestcontainersConfiguration;

@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestData.class })
@SpringBootTest(classes = BorsaligWebApplication.class)
class UserServiceTest {

	private static final String EMAIL = "yaris@test.local";

	@Autowired
	private IUserService userService;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private RoleRepository roleRepository;
	@Autowired
	private PortfolioRepository portfolioRepository;
	@Autowired
	private PasswordEncoder passwordEncoder;
	@Autowired
	private Clock clock;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private JdbcTemplate jdbcTemplate;

	// Portföyü yabancı anahtar siler (ON DELETE CASCADE). Aynı container'ı kullanan testlere veri kalmaz.
	@AfterEach
	void cleanUp() {
		jdbcTemplate.update("DELETE FROM users WHERE email = ?", EMAIL);
	}

	@Test
	@DisplayName("FR-AUTH-03 aynı anda gelen iki kayıttan ikincisi CONFLICT alır, tek kullanıcı ve tek portföy kalır")
	void ayniAndaIkiKayit() {
		// createUser şifreyi, e-posta kontrolünden SONRA ve kayıttan ÖNCE hash'ler. Rakip kayıt tam o anda,
		// kendi transaction'ında tamamlanır. İş parçacığı ve bekleme olmadığı için sonuç her seferinde aynıdır.
		PasswordEncoder rivalInBetween = new PasswordEncoder() {
			@Override
			public String encode(CharSequence rawPassword) {
				TransactionTemplate rival = new TransactionTemplate(transactionManager);
				rival.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
				rival.executeWithoutResult(
						status -> userService.createUser(EMAIL, "rakip-sifre", "Rakip", RoleName.INVESTOR));
				return passwordEncoder.encode(rawPassword);
			}

			@Override
			public boolean matches(CharSequence rawPassword, String encodedPassword) {
				return passwordEncoder.matches(rawPassword, encodedPassword);
			}
		};
		UserServiceImpl late = new UserServiceImpl(userRepository, roleRepository, portfolioRepository,
				rivalInBetween, clock);
		TransactionTemplate transaction = new TransactionTemplate(transactionManager);

		assertThatThrownBy(() -> transaction.executeWithoutResult(
				status -> late.createUser(EMAIL, "gec-kalan-sifre", "Geç Kalan", RoleName.INVESTOR)))
				.isInstanceOfSatisfying(BaseException.class,
						e -> assertThat(e.getMessageType()).isEqualTo(MessageType.CONFLICT));

		assertThat(jdbcTemplate.queryForList(
				"SELECT u.display_name FROM users u JOIN portfolios p ON p.user_id = u.id WHERE u.email = ?",
				String.class, EMAIL)).containsExactly("Rakip");
	}
}
