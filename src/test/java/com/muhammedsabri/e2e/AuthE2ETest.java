// P-12.1 – Tarayıcıda kayıt, giriş, oturum ve profil
package com.muhammedsabri.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.E2ETest;

class AuthE2ETest extends E2ETest {

	private static final String WRONG_LOGIN = "E-posta veya şifre hatalı";

	@Test
	@DisplayName("FR-AUTH-06 yanlış şifrede hata görünür ve şifre kutusu boşalır, doğru şifreyle girilir")
	void yanlisSifre() {
		login(createUser("Ali", RoleName.INVESTOR), "yanlis-sifre");

		assertEquals(WRONG_LOGIN, text("login-error"));
		assertEquals("", find("login-password").getDomProperty("value"));
		waitForPage("/giris");

		type("login-password", PASSWORD);
		click("login-submit");

		assertEquals("Ali", text("current-user"));
		waitForPage("/");
	}

	@Test
	@DisplayName("FR-AUTH-12 / FR-AUTH-15 yenilemede sayfa ve oturum korunur, çıkıştan sonra portföy açılmaz")
	void yenilemeVeCikis() {
		login(createUser("Ali", RoleName.INVESTOR));
		click("nav-markets");
		waitForPage("/piyasalar");

		driver.navigate().refresh();

		assertEquals("Ali", text("current-user"));
		waitForPage("/piyasalar");

		logout();
		open("/portfoy");

		waitForPage("/giris");
		find("login-email");
	}

	@Test
	@DisplayName("FR-AUTH-04 kayıtta her hata kendi kutusunun altında görünür, düzeltilince kayıt olunur")
	void hataliKayit() {
		String email = newEmail();
		click("go-register");
		register("", "ali", "1234567");

		assertEquals("Görünen adını yaz", text("register-name-error"));
		assertEquals("Geçerli bir e-posta yaz, örneğin ad@ornek.com", text("register-email-error"));
		assertEquals("Şifre en az 8 karakter olmalı", text("register-password-error"));
		waitForPage("/kayit");

		register("Ali", email, PASSWORD);

		find("login-registered");
		waitForPage("/giris");
	}

	@Test
	@DisplayName("FR-AUTH-03 kayıtlı e-posta büyük harfle yazılsa da ikinci kez kaydolamaz")
	void ayniEposta() {
		String email = createUser("Ali", RoleName.INVESTOR);
		click("go-register");
		register("Ayşe", email.toUpperCase(Locale.ROOT), PASSWORD);

		assertEquals("Bu e-posta kayıtlı", text("register-email-error"));
		waitForPage("/kayit");
	}

	@Test
	@DisplayName("FR-AUTH-10 24 saat sonra oturum kapanır, nedeni giriş sayfasında yazar")
	void suresiDolanOturum() {
		String email = createUser("Ali", RoleName.INVESTOR);
		login(email);

		clock.set(START.plusDays(1).plusSeconds(1));
		click("nav-markets");

		assertEquals("Oturumun sona erdi, yeniden giriş yap", text("login-error"));
		waitForPage("/giris");

		login(email);
		assertEquals("Ali", text("current-user"));
	}

	@Test
	@DisplayName("FR-AUTH-13 değişen ad menüde hemen görünür ve yenilemede kalır")
	void adDegistirme() {
		login(createUser("Ali", RoleName.INVESTOR));
		click("nav-profile");
		type("profile-name", "Ali Kaya");
		click("profile-submit");

		waitForText("current-user", "Ali Kaya");

		driver.navigate().refresh();
		assertEquals("Ali Kaya", text("current-user"));
	}

	@Test
	@DisplayName("FR-AUTH-14 eski şifre yanlışsa reddedilir, değişince sadece yeni şifreyle girilir")
	void sifreDegistirme() {
		String email = createUser("Ali", RoleName.INVESTOR);
		String newPassword = "yepyeni-sifre";
		login(email);
		click("nav-profile");

		changePassword("yanlis-sifre", newPassword);
		assertEquals("Eski şifre yanlış", text("password-old-error"));
		assertEquals("Ali", text("current-user"));

		changePassword(PASSWORD, newPassword);
		waitForText("toast", "Şifren değiştirildi");

		logout();
		login(email, PASSWORD);
		assertEquals(WRONG_LOGIN, text("login-error"));

		login(email, newPassword);
		assertEquals("Ali", text("current-user"));
	}

	private void changePassword(String oldPassword, String newPassword) {
		type("password-old", oldPassword);
		type("password-new", newPassword);
		type("password-repeat", newPassword);
		click("password-submit");
	}
}
