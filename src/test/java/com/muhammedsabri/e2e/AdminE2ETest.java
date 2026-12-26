// P-12.6 – Tarayıcıda yönetim: kullanıcılar, rol yetkileri, duyuru, yeni varlık ve yetkisiz erişim
package com.muhammedsabri.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.beans.factory.annotation.Autowired;

import com.muhammedsabri.dto.DtoRolePermissionsIU;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.service.IRoleService;
import com.muhammedsabri.support.E2ETest;

// Yöneticinin yaptığı değişikliğe her testte etkilenen kullanıcının kendi ekranından bakılır.
class AdminE2ETest extends E2ETest {

	private static final List<String> ADMIN_MENU = List.of("nav-users", "nav-roles", "nav-market-admin", "nav-reports");

	@Autowired
	private IRoleService roleService;

	// Rol bütün testlerde ortaktır, test yarıda kırılsa da eski hâline döner.
	@AfterEach
	void restoreViewerRole() {
		Long viewerId = roleService.listRoles().stream()
				.filter(role -> role.name() == RoleName.VIEWER)
				.findFirst().orElseThrow().id();
		roleService.updatePermissions(viewerId, new DtoRolePermissionsIU(List.of("LEAGUE_READ")));
	}

	@Test
	@DisplayName("FR-USR-03 Admin'in eklediği Piyasa Yöneticisi girer ve sadece kendi yönetim menüsünü görür")
	void kullaniciEkleme() {
		String email = newEmail();
		login(createUser("Yönetici", RoleName.ADMIN));
		click("nav-users");
		click("user-create");
		type("user-form-name", "Mert");
		type("user-form-email", email);
		type("user-form-password", PASSWORD);
		click("role-option-MARKET_MANAGER");
		click("user-form-submit");

		assertEquals("Mert", text("user-name"));
		assertEquals("Piyasa Yöneticisi", text("user-role"));
		logout();

		login(email);
		assertEquals("Mert", text("current-user"));
		assertTrue(exists("nav-market-admin"));
		assertFalse(exists("nav-users"));
		assertFalse(exists("nav-roles"));
	}

	@Test
	@DisplayName("FR-USR-05 / FR-AUTH-07 pasifleştirilen kullanıcı giremez, aktifleştirilince yeniden girer")
	void pasiflestirme() {
		String admin = createUser("Yönetici", RoleName.ADMIN);
		String ali = createUser("Ali", RoleName.INVESTOR);

		login(admin);
		openUser(ali);
		assertEquals("Aktif", text("user-status"));
		click("user-deactivate");
		click("confirm-yes");
		waitForText("user-status", "Pasif");
		logout();

		login(ali, PASSWORD);
		assertEquals("Hesabınız pasif", text("login-error"));
		waitForPage("/giris");

		login(admin);
		openUser(ali);
		click("user-activate");
		click("confirm-yes");
		waitForText("user-status", "Aktif");
		logout();

		login(ali);
		assertEquals("Ali", text("current-user"));
	}

	@Test
	@DisplayName("FR-ROLE-03 / FR-ROLE-04 rolden alınan yetki menüden kalkar, geri verilince yeniden giriş gerekmez")
	void rolYetkisi() {
		login(createUser("Yönetici", RoleName.ADMIN));
		click("nav-roles");
		click("role-tab-VIEWER");
		click("permission-LEAGUE_READ");
		assertEquals("1 değişiklik kaydedilmedi", text("role-changes"));
		click("role-save");
		waitForText("toast", "Yetkiler güncellendi");
		logout();

		login(createUser("İzleyici", RoleName.VIEWER));
		find("nav-markets");
		assertFalse(exists("nav-leagues"));

		restoreViewerRole();
		driver.navigate().refresh();
		find("nav-leagues");
	}

	@Test
	@DisplayName("FR-ANN-01 / FR-ANN-02 Piyasa Yöneticisi'nin duyurusu yatırımcının ana sayfasında görünür")
	void duyuru() {
		login(createUser("Mert", RoleName.MARKET_MANAGER));
		click("nav-market-admin");
		click("admin-tab-announcements");
		click("announcement-create");
		type("announcement-form-title", "Bayram tatili");
		type("announcement-form-body", "BIST cuma günü kapalı.");
		click("announcement-form-submit");
		waitForText("toast", "Duyuru yayınlandı");
		logout();

		login(createUser("Ali", RoleName.INVESTOR));
		wait.until(ExpectedConditions.textToBe(byTestIdPrefix("home-announcement-"), "Bayram tatili"));
	}

	@Test
	@DisplayName("FR-MKT-10 Piyasa Yöneticisi'nin eklediği varlığı yatırımcı arayıp bulur")
	void varlikEkleme() {
		login(createUser("Mert", RoleName.MARKET_MANAGER));
		click("nav-market-admin");
		click("instrument-create");
		select("instrument-form-market", "BIST");
		select("instrument-form-sector", "Enerji");
		type("instrument-form-symbol", "enjsa"); // büyük harfe çevrilir
		type("instrument-form-name", "Enerjisa");
		type("instrument-form-price", "72,50");
		click("instrument-form-submit");
		waitForText("toast", "ENJSA eklendi");
		logout();

		login(createUser("Ali", RoleName.INVESTOR));
		click("nav-markets");
		type("instrument-search", "enerjisa");
		waitForText("instrument-count", "1 varlık");
		click("instrument-row-ENJSA");
		waitForText("instrument-symbol", "ENJSA");
		assertEquals("72,50 ₺", text("instrument-price"));
		assertEquals("Enerji", text("instrument-sector"));
	}

	@Test
	@DisplayName("FR-USR-08 / FR-ROLE-06 / FR-MKT-13 / FR-RPT-04 yatırımcı yönetim menüsünü görmez, adresleri açamaz")
	void yetkisizErisim() {
		login(createUser("Ali", RoleName.INVESTOR));
		find("nav-markets");
		ADMIN_MENU.forEach(item -> assertFalse(exists(item), item));

		for (String page : List.of("kullanicilar", "roller", "piyasa", "raporlar")) {
			open("/yonetim/" + page);
			assertEquals("Bu sayfaya erişim yetkin yok", text("toast"), page);
			waitForPage("/");
		}
	}

	// ---- Adımlar ----

	private void openUser(String email) {
		click("nav-users");
		type("users-search", email);
		waitForText("users-count", "1 kullanıcı");
		wait.until(ExpectedConditions.elementToBeClickable(byTestIdPrefix("user-link-"))).click();
		waitForText("user-email", email);
	}
}
