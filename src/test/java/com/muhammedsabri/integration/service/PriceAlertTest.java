// P-9.6 – Fiyat alarmının tetiklenmesi (fiyat adresi, piyasa olayı, simülatör adımı ve çakışmalar)
package com.muhammedsabri.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.dto.DtoAlertIU;
import com.muhammedsabri.model.AlertCondition;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.service.IPriceAlertService;
import com.muhammedsabri.service.IPriceService;
import com.muhammedsabri.support.TradingIntegrationTest;

class PriceAlertTest extends TradingIntegrationTest {

	@Autowired
	private IPriceAlertService priceAlertService;
	@Autowired
	private IPriceService priceService;

	private Investor ali;
	private Investor veli;
	private Long marketId;
	private Long instrumentId;
	private String symbol;

	// Varlığın başlangıç fiyatı 100.
	@BeforeEach
	void setUp() throws Exception {
		ali = investor("100.00");
		veli = investor("100.00");
		marketId = addMarket("00:00", "00:00", true);
		instrumentId = addInstrument(marketId, addSector());
		symbol = symbol(instrumentId);
	}

	// ---- Eşik ----

	@Test
	@DisplayName("FR-ALR-02 / FR-ALR-04 / NFR-TST-01 ABOVE 110 ve BELOW 90 tam eşikte ve birer kez tetiklenir")
	void esik() throws Exception {
		Long above = alert(ali, instrumentId, AlertCondition.ABOVE, "110");
		Long below = alert(ali, instrumentId, AlertCondition.BELOW, "90");

		price("109.99");
		assertThat(notifications(ali)).isEmpty();
		price("110.00");
		assertThat(notifications(ali)).containsExactly(body("110,00", "110,00"));
		assertThat(active(above)).isFalse();
		price("111");
		assertThat(notifications(ali)).hasSize(1);

		price("90.0001");
		assertThat(notifications(ali)).hasSize(1);
		assertThat(active(below)).isTrue();
		price("90");
		assertThat(notifications(ali)).containsExactly(body("110,00", "110,00"), body("90,00", "90,00"));
		price("80");
		assertThat(notifications(ali)).hasSize(2);
	}

	@Test
	@DisplayName("FR-ALR-03 / FR-NTF-05 tetiklenen alarmda triggeredAt dolar, sahibine okunmamış PRICE_ALERT bildirimi gider")
	void tetiklenenAlarm() throws Exception {
		Long alertId = alert(ali, instrumentId, AlertCondition.ABOVE, "110");
		Long other = alert(veli, instrumentId, AlertCondition.ABOVE, "150");
		clock.set(LOGIN.plusMinutes(5));

		price("112.35");

		assertThat(jdbcTemplate.queryForObject("SELECT triggered_at FROM price_alerts WHERE id = ?", Timestamp.class,
				alertId)).isEqualTo(Timestamp.valueOf(LOGIN.plusMinutes(5)));
		assertThat(jdbcTemplate.queryForMap("SELECT * FROM notifications WHERE user_id = ?", ali.userId()))
				.containsEntry("type", "PRICE_ALERT").containsEntry("title", "Fiyat alarmı: " + symbol)
				.containsEntry("body", body("110,00", "112,35")).containsEntry("is_read", false)
				.containsEntry("created_at", Timestamp.valueOf(LOGIN.plusMinutes(5)));
		assertThat(active(other)).isTrue();
		assertThat(notifications(veli)).isEmpty();
	}

	@Test
	@DisplayName("FR-ALR-05 fiyat 120 iken kurulan ABOVE 110 kurulunca değil, fiyat 119'a değişince tetiklenir")
	void kosuluZatenSaglanan() throws Exception {
		price("120");
		Long alertId = alert(ali, instrumentId, AlertCondition.ABOVE, "110");
		assertThat(active(alertId)).isTrue();
		assertThat(notifications(ali)).isEmpty();

		price("119");

		assertThat(active(alertId)).isFalse();
		assertThat(notifications(ali)).containsExactly(body("110,00", "119,00"));
	}

	// ---- Fiyatı değiştiren diğer yollar ----

	@Test
	@DisplayName("FR-ALR-02 / FR-SIM-08 piyasa olayı alarmı kapalı piyasada da tetikler: 100 → −%10, BELOW 95")
	void piyasaOlayi() throws Exception {
		Long closedMarket = addMarket("11:00", "18:00", true);
		Long closed = addInstrument(closedMarket, addSector());
		Long triggered = alert(ali, closed, AlertCondition.BELOW, "95");
		Long waiting = alert(ali, closed, AlertCondition.BELOW, "89.9999");
		Long otherMarket = alert(ali, instrumentId, AlertCondition.BELOW, "100");

		mockMvc.perform(withToken(withBody(post("/api/v1/admin/market-events"), """
				{"targetType": "MARKET", "targetId": %d, "percent": -10}""".formatted(closedMarket)),
				registerAs(RoleName.MARKET_MANAGER))).andExpect(status().isOk());

		assertThat(active(triggered)).isFalse();
		assertThat(active(waiting)).isTrue();
		assertThat(active(otherMarket)).isTrue();
		assertThat(notifications(ali))
				.containsExactly(symbol(closed) + " 95,00 TL hedefinize ulaştı. Şu anki fiyat: 90,00 TL");
	}

	// Hedef 0,0001: yeni fiyat rastgele ne olursa olsun koşul sağlanır, sonuç şansa bağlı kalmaz.
	@Test
	@DisplayName("FR-ALR-02 simülatör adımı açık piyasanın alarmını tetikler, kapalı piyasanınkini tetiklemez")
	void simulatorAdimi() {
		Long open = alert(ali, instrumentId, AlertCondition.ABOVE, "0.0001");
		Long closed = alert(ali, addInstrument(addMarket("11:00", "18:00", true), addSector()), AlertCondition.ABOVE,
				"0.0001");

		priceService.simulateStep();

		assertThat(active(open)).isFalse();
		assertThat(active(closed)).isTrue();
		assertThat(notifications(ali)).hasSize(1);
	}

	@Test
	@DisplayName("FR-ALR-02 / FR-SIM-06 dakikalık kayıt fiyatı değiştirmez, alarm da tetiklenmez")
	void dakikalikKayit() {
		Long alertId = alert(ali, instrumentId, AlertCondition.ABOVE, "0.0001");

		priceService.recordHistory();

		assertThat(active(alertId)).isTrue();
	}

	// ---- Aynı anda gelen işlemler ----

	@Test
	@DisplayName("FR-ALR-03 alarm silinirken gelen fiyat yazılır, diğer kullanıcının bildirimi oluşur, silineninki oluşmaz")
	void silinirkenFiyat() throws Exception {
		Long deleted = alert(ali, instrumentId, AlertCondition.ABOVE, "110");
		alert(veli, instrumentId, AlertCondition.ABOVE, "110");

		late(() -> priceAlertService.delete(ali.userId(), deleted), () -> changePrice("111")).andExpect(status().isOk());

		assertThat(currentPrice()).isEqualByComparingTo("111");
		assertThat(notifications(ali)).isEmpty();
		assertThat(notifications(veli)).hasSize(1);
	}

	@Test
	@DisplayName("FR-ALR-04 aynı anda iki fiyat değişikliğinde alarm tek bildirim üretir")
	void ayniAndaIkiFiyat() throws Exception {
		alert(ali, instrumentId, AlertCondition.ABOVE, "110");

		late(() -> priceService.setPrice(symbol, new BigDecimal("111")), () -> changePrice("112"))
				.andExpect(status().isOk());

		assertThat(currentPrice()).isEqualByComparingTo("112");
		assertThat(notifications(ali)).containsExactly(body("110,00", "111,00"));
	}

	// ---- Yardımcılar ----

	private Long alert(Investor user, Long instrumentId, AlertCondition condition, String target) {
		return priceAlertService.create(user.userId(), new DtoAlertIU(instrumentId, condition, new BigDecimal(target)))
				.id();
	}

	private void price(String price) throws Exception {
		changePrice(price).andExpect(status().isOk());
	}

	private ResultActions changePrice(String price) throws Exception {
		return mockMvc.perform(withToken(post("/api/test/prices/" + symbol).param("price", price), ali.token()));
	}

	private String body(String target, String price) {
		return symbol + " " + target + " TL hedefinize ulaştı. Şu anki fiyat: " + price + " TL";
	}

	private List<String> notifications(Investor user) {
		return jdbcTemplate.queryForList("SELECT body FROM notifications WHERE user_id = ? ORDER BY id", String.class,
				user.userId());
	}

	private boolean active(Long alertId) {
		return count("price_alerts", "id = ? AND active", alertId) == 1;
	}

	private BigDecimal currentPrice() {
		return jdbcTemplate.queryForObject("SELECT current_price FROM instruments WHERE id = ?", BigDecimal.class,
				instrumentId);
	}

	private String symbol(Long instrumentId) {
		return jdbcTemplate.queryForObject("SELECT symbol FROM instruments WHERE id = ?", String.class, instrumentId);
	}
}
