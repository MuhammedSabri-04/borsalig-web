// P-12.1 – Tarayıcıda giriş hatası, sayfa yenileme ve çıkış
package com.muhammedsabri.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.E2ETest;

class AuthE2ETest extends E2ETest {

	@Test
	@DisplayName("FR-AUTH-06 yanlış şifrede hata görünür ve şifre kutusu boşalır, doğru şifreyle girilir")
	void yanlisSifre() {
		type("login-email", createUser("Ali", RoleName.INVESTOR));
		type("login-password", "yanlis-sifre");
		click("login-submit");

		assertEquals("E-posta veya şifre hatalı", text("login-error"));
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
}
