// P-12.5 – Tarayıcıda varlık arama, canlı fiyat, takip listesi ve fiyat alarmı
package com.muhammedsabri.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.support.ui.ExpectedConditions;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.E2ETest;

class MarketE2ETest extends E2ETest {

	@BeforeEach
	void loginAsInvestor() {
		setPrice("THYAO", "100");
		login(createUser("Ali", RoleName.INVESTOR));
	}

	@Test
	@DisplayName("FR-MKT-03 arama ve piyasa süzgeci listeyi daraltır, sayfa yenilenince arama korunur")
	void aramaVeSuzgec() {
		click("nav-markets");
		find("instrument-row-GARAN");

		type("instrument-search", "thy");
		waitForText("instrument-count", "1 varlık");
		assertOnlyThyao();

		driver.navigate().refresh();
		waitForText("instrument-count", "1 varlık");
		assertEquals("thy", find("instrument-search").getDomProperty("value"));
		assertOnlyThyao();

		// THYAO BIST'te: NASDAQ seçilince sonuç kalmaz
		click("market-tab-NASDAQ");
		assertTrue(text("empty-state").contains("Aramana uyan varlık yok"));
		click("clear-filters");
		find("instrument-row-GARAN");
		assertEquals("", find("instrument-search").getDomProperty("value"));
	}

	@Test
	@DisplayName("FR-MKT-04 varlık sayfası açıkken değişen fiyat sayfa yenilenmeden görünür")
	void canliFiyat() {
		openInstrument("THYAO");
		waitForText("instrument-price", "100,00 ₺");

		setPrice("THYAO", "312.5");

		waitForText("instrument-price", "312,50 ₺");
	}

	@Test
	@DisplayName("FR-WCH-01 / FR-WCH-05 / FR-WCH-06 varlık yeni takip listesine eklenir ve listeden çıkarılır")
	void takipListesi() {
		openInstrument("THYAO");
		click("watchlist-add");
		type("watchlist-pick-name", "Havayolları");
		click("watchlist-pick-submit");
		waitForText("toast", "THYAO, Havayolları listesine eklendi");

		click("nav-watchlist");
		waitForText("watchlist-count", "1 varlık");
		assertEquals("THYAO", text("watchlist-link-THYAO"));

		driver.navigate().refresh();
		waitForText("watchlist-count", "1 varlık");

		click("watchlist-remove-THYAO");
		waitForText("watchlist-count", "Boş liste");
		assertFalse(exists("watchlist-link-THYAO"));
	}

	@Test
	@DisplayName("FR-ALR-01 / FR-ALR-02 / FR-ALR-03 / FR-NTF-03 / FR-NTF-04 alarm 109,99'da çalmaz, 110'da çalar ve bildirilir")
	void fiyatAlarmi() {
		openInstrument("THYAO");
		click("alert-create");
		type("alert-price", "110");
		click("alert-submit");
		waitForText("toast", "Alarm kuruldu");

		setPrice("THYAO", "109.99");
		click("nav-alerts");
		waitForAlertStatus("Aktif");

		setPrice("THYAO", "110");
		waitForAlertStatus("Tetiklendi");

		click("nav-notifications");
		waitForText("notification-badge", "1");
		assertEquals("1 okunmamış", text("notification-unread"));
		String notification = driver.findElement(byTestIdPrefix("notification-row-")).getText();
		assertTrue(notification.contains("Fiyat alarmı: THYAO"), notification);

		click("notification-read-all");
		waitForText("notification-unread", "Hepsini okudun");
		assertFalse(exists("notification-badge"));
	}

	private void assertOnlyThyao() {
		assertTrue(exists("instrument-row-THYAO"));
		assertEquals(1, driver.findElements(byTestIdPrefix("instrument-row-")).size());
	}

	// Kullanıcının tek alarmı var.
	private void waitForAlertStatus(String status) {
		wait.until(ExpectedConditions.textToBe(byTestIdPrefix("alert-status-"), status));
	}
}
