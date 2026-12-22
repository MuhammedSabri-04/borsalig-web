// P-5.10 – Kullanıcının yetkileriyle birlikte okunması
package com.muhammedsabri.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.test.context.ActiveProfiles;

import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestData;
import com.muhammedsabri.support.TestcontainersConfiguration;

// @Transactional YOK: JWT filtresi de transaction dışında çalışır. Açık bir transaction lazy yükleme hatasını gizlerdi.
@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestData.class })
@SpringBootTest(classes = BorsaligWebApplication.class)
class UserRepositoryTest {

	// ROLE_INVESTOR + requirements.md "Roller ve varsayılan yetkiler" tablosundaki 8 yatırımcı kodu.
	private static final String[] INVESTOR_AUTHORITIES = { "ROLE_INVESTOR", "ORDER_CREATE", "ORDER_CANCEL",
			"PORTFOLIO_READ", "LEAGUE_CREATE", "LEAGUE_JOIN", "LEAGUE_READ", "WATCHLIST_MANAGE", "ALERT_MANAGE" };

	@Autowired
	private TestData data;
	@Autowired
	private UserRepository userRepository;

	private User user;

	@BeforeEach
	void createUser() {
		user = data.user();
	}

	@AfterEach
	void cleanUp() {
		userRepository.deleteById(user.getId());
	}

	@Test
	@DisplayName("FR-ROLE-04 kullanıcının rolü ve yetkileri transaction dışında da okunur")
	void yetkilerTransactionDisindaOkunur() {
		User byId = userRepository.findWithRoleById(user.getId()).orElseThrow();
		User byEmail = userRepository.findWithRoleByEmail(user.getEmail()).orElseThrow();

		assertThat(byId.getAuthorities()).extracting(GrantedAuthority::getAuthority)
				.containsExactlyInAnyOrder(INVESTOR_AUTHORITIES);
		assertThat(byEmail.getAuthorities()).extracting(GrantedAuthority::getAuthority)
				.containsExactlyInAnyOrder(INVESTOR_AUTHORITIES);
	}

	@Test
	@DisplayName("FR-ROLE-04 düz findById yetkileri getirmez, filtre bu yüzden findWithRoleById kullanır")
	void duzFindByIdYetmez() {
		User plain = userRepository.findById(user.getId()).orElseThrow();

		assertThatThrownBy(plain::getAuthorities).isInstanceOf(LazyInitializationException.class);
	}
}
