// P-12.2 – Tarayıcıda ligler: kurma, davet koduyla katılma, yönetme, sıralama ve bitiş
package com.muhammedsabri.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.beans.factory.annotation.Autowired;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.service.ILeagueService;
import com.muhammedsabri.support.E2ETest;

class LeagueE2ETest extends E2ETest {

	private static final String LEAGUE = "Kampüs Ligi";
	private static final String NO_LEAGUE = "Bu davet koduyla bir lig bulunamadı";

	// Kurulan ligler 22 Ara 10:00'da başlar, 28 Ara 18:00'de biter.
	private static final LocalDate START_DATE = LocalDate.of(2026, 12, 22);
	private static final LocalDate END_DATE = LocalDate.of(2026, 12, 28);
	private static final LocalDateTime LEAGUE_STARTED = START_DATE.atTime(11, 0);
	private static final LocalDateTime LEAGUE_ENDED = END_DATE.atTime(18, 0);

	@Autowired
	private ILeagueService leagueService;

	@Test
	@DisplayName("FR-AUTH-01 / FR-PRT-01 / FR-LGE-01 / FR-LGE-11 kayıt → giriş → lig kurma → davet kodu")
	void kayittanDavetKoduna() {
		String email = newEmail();
		click("go-register");
		register("Ali", email, PASSWORD);

		assertTrue(text("login-registered").contains("Hesabın açıldı"));
		assertEquals(email, find("login-email").getDomProperty("value"));
		type("login-password", PASSWORD);
		click("login-submit");

		assertEquals("Ali", text("current-user"));
		assertEquals("100.000,00 ₺", text("home-portfolio-total"));

		String code = createLeague();

		assertTrue(code.matches("[A-HJKMNP-Z2-9]{8}"), code); // 0, O, 1, I ve L yok
		assertEquals("Başlamadı", text("league-status"));
		assertEquals("1 üye", text("league-member-count"));
	}

	@Test
	@DisplayName("FR-LGE-03 ikinci kullanıcı davet koduyla katılır, lig portföyü 50.000 nakitle açılır")
	void koduylaKatilma() {
		login(createUser("Ali", RoleName.INVESTOR));
		String code = createLeague();
		logout();

		login(createUser("Zeynep", RoleName.INVESTOR));
		joinLeague(code);

		assertEquals(LEAGUE, text("league-title"));
		assertEquals("2 üye", text("league-member-count"));

		click("nav-portfolio");
		select("portfolio-select", LEAGUE + " (Başlamadı)");
		waitForText("portfolio-cash", "50.000,00 ₺");
	}

	@Test
	@DisplayName("FR-LGE-12 / FR-LGE-13 / FR-LGE-25 fiyat 100 → 101 olunca Ali sayfa yenilenmeden 1. sıraya geçer")
	void fiyatDegisinceSiralama() {
		String ali = createUser("Ali", RoleName.INVESTOR);
		startLeagueWithTwoMembers(ali);
		login(ali);
		buyHundredThyaoAtHundred();
		openLeague();

		// Ali: 50.000 − 10.000 − komisyon 20 = 39.980 nakit + 100 × 100 = 49.980
		assertEquals("Devam ediyor", text("league-status"));
		assertRank(1, "Zeynep", "50.000,00 ₺", "0,00 ₺");
		assertRank(2, "Sen", "49.980,00 ₺", "−20,00 ₺");

		setPrice("THYAO", "101");

		// 39.980 + 100 × 101 = 50.080
		waitForText("ranking-name-1", "Sen");
		assertRank(1, "Sen", "50.080,00 ₺", "+80,00 ₺");
		assertRank(2, "Zeynep", "50.000,00 ₺", "0,00 ₺");
	}

	@Test
	@DisplayName("FR-LGE-04 / FR-LGE-06 kendi liginin ve olmayan bir ligin koduyla katılınamaz")
	void gecersizKatilma() {
		login(createUser("Ali", RoleName.INVESTOR));
		String code = createLeague();

		joinLeague(code);
		assertEquals("Zaten bu ligin üyesisiniz", text("league-join-error"));

		type("league-join-code", "ZZZZZZZZ");
		click("league-join-submit");
		waitForText("league-join-error", NO_LEAGUE);

		click("league-join-cancel");
		openLeague();
		assertEquals("1 üye", text("league-member-count"));
	}

	@Test
	@DisplayName("FR-LGE-05 başlamış lige katılınamaz")
	void baslamisLigeKatilma() {
		login(createUser("Ali", RoleName.INVESTOR));
		String code = createLeague();
		logout();

		clock.set(LEAGUE_STARTED);
		login(createUser("Zeynep", RoleName.INVESTOR));
		joinLeague(code);

		assertEquals("Lig başladı, artık katılamazsınız", text("league-join-error"));
		click("league-join-cancel");
		assertNoLeagues();
	}

	@Test
	@DisplayName("FR-LGE-07 / FR-LGE-21 kurucu ligin adını değiştirir, sonra ligi siler")
	void duzenlemeVeSilme() {
		login(createUser("Ali", RoleName.INVESTOR));
		createLeague();

		click("league-edit");
		assertEquals("true", find("league-balance").getDomProperty("readOnly"));
		type("league-name", "Yurt Ligi");
		click("league-submit");
		waitForText("league-title", "Yurt Ligi");

		click("league-delete");
		click("confirm-no");
		wait.until(ExpectedConditions.invisibilityOfElementLocated(byTestId("confirm-dialog")));
		assertEquals("Yurt Ligi", text("league-title"));

		click("league-delete");
		click("confirm-yes");
		waitForPage("/ligler");
		assertNoLeagues();
	}

	@Test
	@DisplayName("FR-LGE-09 çıkarılan üye eski kodla giremez, yenilenen kodla girer")
	void uyeCikarma() {
		String ali = createUser("Ali", RoleName.INVESTOR);
		String zeynep = createUser("Zeynep", RoleName.INVESTOR);
		login(ali);
		String oldCode = createLeague();
		logout();
		login(zeynep);
		joinLeague(oldCode);
		find("league-title");
		logout();

		login(ali);
		openLeague();
		assertEquals("2 üye", text("league-member-count"));
		wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector("[data-testid^='member-remove-']"))).click();
		click("confirm-yes");

		waitForText("league-member-count", "1 üye");
		String newCode = text("league-invite-code");
		assertNotEquals(oldCode, newCode);
		logout();

		login(zeynep);
		joinLeague(oldCode);
		assertEquals(NO_LEAGUE, text("league-join-error"));
		type("league-join-code", newCode);
		click("league-join-submit");
		assertEquals("2 üye", text("league-member-count"));
	}

	@Test
	@DisplayName("FR-LGE-22 üye başlamamış ligden ayrılınca üye sayısı düşer, davet kodunu göremez")
	void ligdenAyrilma() {
		login(createUser("Ali", RoleName.INVESTOR));
		String code = createLeague();
		logout();
		login(createUser("Zeynep", RoleName.INVESTOR));
		joinLeague(code);
		assertEquals(code, text("league-invite-code"));

		click("league-leave");
		click("confirm-yes");

		waitForText("league-member-count", "1 üye");
		assertFalse(exists("league-invite-code"));
		click("nav-leagues");
		assertNoLeagues();
	}

	@Test
	@DisplayName("FR-LGE-15 / FR-LGE-16 / FR-NTF-05 lig bitince kazanan bildirilir, sıralama sonraki fiyatla değişmez")
	void ligBitisi() {
		String ali = createUser("Ali", RoleName.INVESTOR);
		String zeynep = createUser("Zeynep", RoleName.INVESTOR);
		Long leagueId = startLeagueWithTwoMembers(ali, zeynep);
		login(ali);
		buyHundredThyaoAtHundred();
		logout();

		setPrice("THYAO", "110");
		clock.set(LEAGUE_ENDED);
		leagueService.finish(leagueId);

		login(zeynep);
		assertEquals("1", text("notification-badge"));
		openLeague();
		assertFinishedWithAliFirst();

		setPrice("THYAO", "50");
		driver.navigate().refresh();
		assertFinishedWithAliFirst();
	}

	// ---- Adımlar ----

	// Lig sayfasında biter, davet kodunu döner.
	private String createLeague() {
		click("nav-leagues");
		click("league-create");
		type("league-name", LEAGUE);
		type("league-balance", "50000");
		setDate("league-start-date", START_DATE);
		setDate("league-end-date", END_DATE);
		click("league-submit");
		assertEquals(LEAGUE, text("league-title"));
		return text("league-invite-code");
	}

	private void joinLeague(String code) {
		click("nav-leagues");
		click("league-join");
		type("league-join-code", code);
		click("league-join-submit");
	}

	private void openLeague() {
		click("nav-leagues");
		wait.until(ExpectedConditions.elementToBeClickable(By.linkText(LEAGUE))).click();
		assertEquals(LEAGUE, text("league-title"));
	}

	// Ali kurar, Zeynep katılır, lig başlar. Giriş sayfasında biter, ligin id'sini döner.
	private Long startLeagueWithTwoMembers(String ali) {
		return startLeagueWithTwoMembers(ali, createUser("Zeynep", RoleName.INVESTOR));
	}

	private Long startLeagueWithTwoMembers(String ali, String zeynep) {
		login(ali);
		String code = createLeague();
		String url = driver.getCurrentUrl();
		logout();
		login(zeynep);
		joinLeague(code);
		assertEquals("2 üye", text("league-member-count"));
		logout();
		clock.set(LEAGUE_STARTED);
		return Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
	}

	private void buyHundredThyaoAtHundred() {
		setPrice("THYAO", "100");
		click("nav-markets");
		click("instrument-row-THYAO");
		select("order-portfolio", LEAGUE);
		type("order-quantity", "100");
		click("order-submit");
		assertTrue(text("order-result").contains("100 adet THYAO aldın"));
	}

	private void assertRank(int rank, String name, String total, String profit) {
		assertEquals(name, text("ranking-name-" + rank));
		assertEquals(total, text("ranking-total-" + rank));
		assertEquals(profit, text("ranking-profit-" + rank));
	}

	// Ali: 39.980 + 100 × 110 = 50.980
	private void assertFinishedWithAliFirst() {
		assertEquals("Bitti", text("league-status"));
		assertEquals("Ali", text("league-winner"));
		assertRank(1, "Ali", "50.980,00 ₺", "+980,00 ₺");
		assertRank(2, "Sen", "50.000,00 ₺", "0,00 ₺");
	}

	private void assertNoLeagues() {
		assertTrue(text("empty-state").contains("Henüz bir ligde değilsin"));
	}
}
