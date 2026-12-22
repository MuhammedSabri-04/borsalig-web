// P-4.5 – ci profilinde her rolden hazır test kullanıcısı, P-5.6 – createUser'a bağlandı
package com.muhammedsabri.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.repository.UserRepository;
import com.muhammedsabri.service.IUserService;

// Sadece ci profilinde çalışır (AI ajanı bu kullanıcılarla API'yi dener). Canlıda bu bean hiç oluşmaz.
// Şifreler ortam değişkeninden geldiği için V2__seed.sql'e değil buraya yazıldı (NFR-TST-06).
@Component
@Profile("ci")
public class CiTestUserInitializer implements ApplicationRunner {

	// İki yatırımcı: biri diğerinin portföyüne erişmeyi denesin diye (INV-07).
	static final List<TestUser> USERS = List.of(
			new TestUser("admin@borsalig.test", "Test Admin", RoleName.ADMIN),
			new TestUser("manager@borsalig.test", "Test Yönetici", RoleName.MARKET_MANAGER),
			new TestUser("investor1@borsalig.test", "Test Yatırımcı 1", RoleName.INVESTOR),
			new TestUser("investor2@borsalig.test", "Test Yatırımcı 2", RoleName.INVESTOR),
			new TestUser("viewer@borsalig.test", "Test İzleyici", RoleName.VIEWER));

	private final IUserService userService;
	private final UserRepository userRepository;
	private final String password;

	public CiTestUserInitializer(IUserService userService, UserRepository userRepository,
			@Value("${test-users.password}") String password) {
		this.userService = userService;
		this.userRepository = userRepository;
		this.password = password;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		for (TestUser testUser : USERS) {
			// İdempotent: aynı veritabanıyla ikinci açılışta kullanıcı tekrar oluşmaz.
			if (!userRepository.existsByEmail(testUser.email())) {
				// Kayıtla aynı metot: kişisel portföy de burada açılır (FR-PRT-01).
				userService.createUser(testUser.email(), password, testUser.displayName(), testUser.role());
			}
		}
	}

	record TestUser(String email, String displayName, RoleName role) {
	}
}
