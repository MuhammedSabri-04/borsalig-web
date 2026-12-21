// P-4.6 – portfolios tablosunda optimistic locking (@Version)
package com.muhammedsabri.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import com.muhammedsabri.model.Portfolio;
import com.muhammedsabri.model.User;
import com.muhammedsabri.repository.PortfolioRepository;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.starter.BorsaligWebApplication;
import com.muhammedsabri.support.TestData;
import com.muhammedsabri.support.TestcontainersConfiguration;

// Bu sınıfta @Transactional YOK: her repository çağrısı kendi transaction'ında çalışır,
// böylece iki ayrı isteğin aynı portföyü okuyup değiştirmesi canlandırılır. Kurulan veri sonda silinir.
@Tag("integration")
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, TestData.class })
@SpringBootTest(classes = BorsaligWebApplication.class)
class OptimisticLockTest {

	@Autowired
	private TestData data;
	@Autowired
	private UserRepository userRepository;
	@Autowired
	private PortfolioRepository portfolioRepository;

	private User user;

	@AfterEach
	void cleanUp() {
		if (user != null) {
			// portfolios.user_id CASCADE: kullanıcıyla birlikte portföyü de silinir.
			userRepository.deleteById(user.getId());
		}
	}

	@Test
	@DisplayName("FR-TRD-19 aynı portföyü eski sürümüyle değiştiren ikinci kayıt optimistic lock hatası alır")
	void staleUpdateIsRejected() {
		user = data.user();
		Long id = data.personalPortfolio(user).getId();

		// İki istek portföyü aynı anda okur: ikisi de version 0'ı görür.
		Portfolio first = portfolioRepository.findById(id).orElseThrow();
		Portfolio second = portfolioRepository.findById(id).orElseThrow();
		assertThat(first.getVersion()).isZero();

		first.setCashBalance(new BigDecimal("99000.00"));
		portfolioRepository.save(first);

		second.setCashBalance(new BigDecimal("98000.00"));
		assertThatThrownBy(() -> portfolioRepository.save(second))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);

		// İlk değişiklik kalır, ikincisi yazılmaz; version bir artar.
		Portfolio saved = portfolioRepository.findById(id).orElseThrow();
		assertThat(saved.getCashBalance()).isEqualByComparingTo("99000.00");
		assertThat(saved.getVersion()).isEqualTo(1L);
	}
}
