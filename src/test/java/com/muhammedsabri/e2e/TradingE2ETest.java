// P-12.3 – Tarayıcıda alım, satış, red, kapalı piyasada kuyruk ve İzleyici
package com.muhammedsabri.e2e;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.springframework.beans.factory.annotation.Autowired;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.service.IOrderQueueService;
import com.muhammedsabri.support.E2ETest;

// Hesaplar kişisel portföyün 100.000 nakdiyle, THYAO 100'den ve BIST'in 0,0020 komisyonuyla yapıldı.
class TradingE2ETest extends E2ETest {

	private static final LocalDateTime BEFORE_OPENING = START.withHour(9); // BIST 10:00'da açılır

	@Autowired
	private IOrderQueueService orderQueueService;

	@BeforeEach
	void fixPrice() {
		setPrice("THYAO", "100");
	}

	@Test
	@DisplayName("FR-TRD-02 / FR-PRT-03 / FR-PRT-04 alınan hisse portföyde görünür, nakit 100.000 → 98.998")
	void alim() {
		login(createUser("Ali", RoleName.INVESTOR));
		openInstrument("THYAO");

		type("order-quantity", "10");
		waitForText("order-available", "Kullanılabilir nakit: 100.000,00 ₺");
		assertEquals("1.000,00 ₺", text("order-total"));
		assertTrue(pageText().contains("Emir ver")); // İzleyici testi bu yazının olmadığına bakar

		click("order-submit");
		assertTrue(text("order-result").contains("10 adet THYAO aldın."));

		// 10 × 100 = 1.000, komisyon 2 → nakit 98.998, toplam 98.998 + 1.000
		click("go-portfolio");
		assertEquals("10", text("holding-quantity-THYAO"));
		assertEquals("98.998,00 ₺", text("portfolio-cash"));
		assertEquals("1.000,00 ₺", text("portfolio-holdings-value"));
		assertEquals("99.998,00 ₺", text("portfolio-total"));
		assertEquals("Zarar −2,00 ₺", text("portfolio-profit"));
	}

	@Test
	@DisplayName("FR-TRD-17 / INV-08 İzleyici fiyatı görür, emir formunu ve portföy menülerini görmez")
	void izleyici() {
		login(createUser("İzleyici", RoleName.VIEWER));
		find("nav-markets");
		assertFalse(exists("nav-portfolio"));
		assertFalse(exists("nav-orders"));

		openInstrument("THYAO");
		assertEquals("100,00 ₺", text("instrument-price"));

		// Form fiyattan sonra yüklenir. Yeni fiyat gelene kadar beklenir ki "form yok" erken söylenmiş olmasın.
		setPrice("THYAO", "101");
		waitForText("instrument-price", "101,00 ₺");
		assertFalse(pageText().contains("Emir ver"));
		assertFalse(exists("order-quantity"));
		assertFalse(exists("order-submit"));

		open("/portfoy");
		assertEquals("Bu sayfaya erişim yetkin yok", text("toast"));
		waitForPage("/");
	}

	@Test
	@DisplayName("FR-TRD-01 yetersiz bakiyeyle alım reddedilir, nakit 100.000 kalır")
	void yetersizBakiye() {
		login(createUser("Ali", RoleName.INVESTOR));
		openInstrument("THYAO");

		// 1.000 × 100 = 100.000, komisyonla 100.200 gerekir
		type("order-quantity", "1000");
		click("order-submit");
		assertTrue(text("order-error").contains("Yetersiz bakiye"));

		click("go-orders");
		waitForOrderStatus("Reddedildi");
		click("nav-portfolio");
		assertEquals("100.000,00 ₺", text("portfolio-cash"));
		assertFalse(exists("holding-quantity-THYAO"));
	}

	@Test
	@DisplayName("FR-TRD-05 / FR-TRD-06 hepsi satılınca pozisyon kalkar, nakit 98.998 → 100.095,80")
	void hepsiniSatma() {
		login(createUser("Ali", RoleName.INVESTOR));
		openInstrument("THYAO");
		type("order-quantity", "10");
		click("order-submit");
		find("order-result");

		setPrice("THYAO", "110");
		waitForText("instrument-price", "110,00 ₺");
		click("order-new");
		click("order-side-sell");
		click("order-sell-all");
		assertEquals("10", find("order-quantity").getDomProperty("value"));
		click("order-submit");
		assertTrue(text("order-result").contains("10 adet THYAO sattın."));

		// 10 × 110 = 1.100, komisyon 2,20 → 98.998 + 1.097,80
		click("go-portfolio");
		assertEquals("100.095,80 ₺", text("portfolio-cash"));
		assertEquals("100.095,80 ₺", text("portfolio-total"));
		assertFalse(exists("holding-quantity-THYAO"));
	}

	@Test
	@DisplayName("FR-TRD-10 / FR-TRD-20 / FR-TRD-25 / FR-NTF-06 kapalı piyasada verilen emir açılış fiyatından gerçekleşir")
	void kapaliPiyasadaEmir() {
		clock.set(BEFORE_OPENING);
		login(createUser("Ali", RoleName.INVESTOR));
		queueTenThyao();

		// Bloke: 10 × 100 + komisyon 2
		click("go-portfolio");
		assertEquals("1.002,00 ₺", text("portfolio-reserved-cash"));
		assertEquals("98.998,00 ₺", text("portfolio-available-cash"));
		assertEquals("100.000,00 ₺", text("portfolio-cash"));

		clock.set(START);
		setPrice("THYAO", "98");
		orderQueueService.processPending();

		// 10 × 98 = 980, komisyon 1,96 → 100.000 − 981,96
		waitForText("portfolio-cash", "99.018,04 ₺");
		assertEquals("0,00 ₺", text("portfolio-reserved-cash"));
		assertEquals("10", text("holding-quantity-THYAO"));
		click("nav-orders");
		waitForOrderStatus("Gerçekleşti");
		driver.navigate().refresh(); // rozet 30 saniyede bir okunur, o kadar beklenmez
		assertEquals("1", text("notification-badge"));
	}

	@Test
	@DisplayName("FR-TRD-22 bekleyen emir iptal edilince bloke tutar geri açılır")
	void bekleyenEmriIptal() {
		clock.set(BEFORE_OPENING);
		login(createUser("Ali", RoleName.INVESTOR));
		queueTenThyao();

		click("go-orders");
		waitForOrderStatus("Bekliyor");
		wait.until(ExpectedConditions.elementToBeClickable(byTestIdPrefix("order-cancel-"))).click();
		click("confirm-yes");
		waitForOrderStatus("İptal edildi");

		click("nav-portfolio");
		assertEquals("0,00 ₺", text("portfolio-reserved-cash"));
		assertEquals("100.000,00 ₺", text("portfolio-available-cash"));
	}

	// ---- Adımlar ----

	private void queueTenThyao() {
		openInstrument("THYAO");
		assertTrue(text("order-queue-note").contains("Emrin kuyruğa alınır."));
		type("order-quantity", "10");
		click("order-submit");
		assertTrue(text("order-result").contains("Emrin kuyruğa alındı"));
	}

	// Kullanıcının tek emri var.
	private void waitForOrderStatus(String status) {
		wait.until(ExpectedConditions.textToBe(byTestIdPrefix("order-status-"), status));
	}

	private String pageText() {
		return driver.findElement(By.tagName("main")).getText();
	}
}
