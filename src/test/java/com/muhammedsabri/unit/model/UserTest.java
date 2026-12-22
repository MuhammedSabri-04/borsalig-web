// P-5.9 – User'ın Spring Security tarafı ve e-posta küçültme, P-6.7 – hasPermission
package com.muhammedsabri.unit.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;

class UserTest {

	private final Locale defaultLocale = Locale.getDefault();

	@AfterEach
	void restoreLocale() {
		Locale.setDefault(defaultLocale);
	}

	@Test
	@DisplayName("FR-ROLE-04 authority listesi hem rolü hem rolün yetki kodlarını içerir")
	void rolVeYetkiKodlari() {
		User user = investorWith("ORDER_CREATE");

		assertThat(user.getAuthorities()).extracting(GrantedAuthority::getAuthority)
				.containsExactlyInAnyOrder("ROLE_INVESTOR", "ORDER_CREATE");
	}

	@Test
	@DisplayName("NFR-SEC-08 hasPermission rol adına değil yetki koduna bakar")
	void hasPermissionYetkiKodunaBakar() {
		User user = investorWith("ORDER_CREATE");

		assertThat(user.hasPermission("ORDER_CREATE")).isTrue();
		assertThat(user.hasPermission("MARKET_MANAGE")).isFalse();
		assertThat(user.hasPermission("INVESTOR")).isFalse();
		assertThat(user.hasPermission("ROLE_INVESTOR")).isFalse();

		// Admin yetkiyi Yatırımcı rolüne verirse rol adı aynı kalır, sonuç değişir.
		assertThat(investorWith("ORDER_CREATE", "MARKET_MANAGE").hasPermission("MARKET_MANAGE")).isTrue();
	}

	@Test
	@DisplayName("FR-AUTH-11 pasif kullanıcı Spring Security için de devre dışıdır")
	void pasifKullaniciDevreDisi() {
		User user = new User();
		assertThat(user.isEnabled()).isTrue();

		user.setActive(false);
		assertThat(user.isEnabled()).isFalse();
	}

	@Test
	@DisplayName("FR-AUTH-03 e-posta Türkçe sistemde de doğru küçülür (I → i, ı değil)")
	void epostaTurkceSistemdeDogruKuculur() {
		Locale.setDefault(Locale.forLanguageTag("tr-TR"));

		// Tuzağın gerçek olduğu: aynı metin locale verilmeden küçültülünce bozulur.
		assertThat("ALI@X.COM".toLowerCase()).isEqualTo("alı@x.com");
		assertThat(User.normalizeEmail("ALI@X.COM")).isEqualTo("ali@x.com");
	}

	private static User investorWith(String... codes) {
		Role role = new Role();
		role.setName(RoleName.INVESTOR);
		for (String code : codes) {
			Permission permission = new Permission();
			permission.setCode(code);
			role.getPermissions().add(permission);
		}
		User user = new User();
		user.setRole(role);
		return user;
	}
}
