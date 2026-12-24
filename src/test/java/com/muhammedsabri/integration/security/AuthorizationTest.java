// P-5.10 – Rol ve yetki kodu denetimi (değişiklikler aynı token'la denenir), P-10.6 – gerçek yönetim adresleriyle
package com.muhammedsabri.integration.security;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

// Yatırımcının token'ı her testte bir kez, başta alınır. Sonraki bütün istekleri aynı token'la gider.
class AuthorizationTest extends TradingIntegrationTest {

	// requirements.md "Roller ve varsayılan yetkiler" tablosundaki Yatırımcı sütunu.
	private static final List<String> INVESTOR_CODES = List.of("ORDER_CREATE", "ORDER_CANCEL", "PORTFOLIO_READ",
			"LEAGUE_CREATE", "LEAGUE_JOIN", "LEAGUE_READ", "WATCHLIST_MANAGE", "ALERT_MANAGE");

	private Investor investor;
	private String admin;
	private Long instrumentId;

	@BeforeEach
	void setUp() throws Exception {
		investor = investor("100000.00");
		admin = registerAs(RoleName.ADMIN);
		instrumentId = addInstrument(addMarket("00:00", "00:00", true), addSector());
	}

	// Rol-yetki eşlemesi bütün testlerin ortak verisi: her testten sonra seed'deki hâline döner.
	@AfterEach
	void restoreInvestorPermissions() throws Exception {
		setInvestorCodes(INVESTOR_CODES);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "VIEWER", "ADMIN", "MARKET_MANAGER" })
	@DisplayName("INV-08 / NFR-API-02 emir yetkisi olmayan rol ApiError gövdeli 403 alır")
	void yetkisizRol(RoleName role) throws Exception {
		setRole(role);

		buy().andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.exception.code").value("1006"))
				.andExpect(jsonPath("$.exception.message").value("Bu işlem için yetkiniz yok"))
				.andExpect(jsonPath("$.exception.path").value("/api/v1/orders"));
	}

	@Test
	@DisplayName("FR-ROLE-04 / INV-08 Admin yetkiyi rolden alınca aynı token'la emir 403, geri verince 200 alır")
	void yetkiDegisikligiHemenEtkili() throws Exception {
		buy().andExpect(status().isOk());

		setInvestorCodes(INVESTOR_CODES.stream().filter(code -> !code.equals("ORDER_CREATE")).toList());
		buy().andExpect(status().isForbidden());
		// Mobil 403'ten sonra menüsünü bu listeyle yeniler.
		call("/api/v1/users/me").andExpect(jsonPath("$.data.permissions", not(hasItem("ORDER_CREATE"))));

		setInvestorCodes(INVESTOR_CODES);
		buy().andExpect(status().isOk());
	}

	@Test
	@DisplayName("FR-USR-04 / INV-08 Admin rolü değiştirince aynı token bir sonraki istekte yeni rolle çalışır")
	void rolDegisikligiHemenEtkili() throws Exception {
		buy().andExpect(status().isOk());

		setRole(RoleName.VIEWER);
		buy().andExpect(status().isForbidden());

		setRole(RoleName.INVESTOR);
		buy().andExpect(status().isOk());
	}

	@Test
	@DisplayName("NFR-SEC-08 yetki rol adına değil koda bağlıdır: Yatırımcı'ya REPORT_READ verilince rapor açılır")
	void yetkiKodaBagli() throws Exception {
		call("/api/v1/admin/reports").andExpect(status().isForbidden());

		setInvestorCodes(Stream.concat(INVESTOR_CODES.stream(), Stream.of("REPORT_READ")).toList());
		call("/api/v1/admin/reports").andExpect(status().isOk());

		setInvestorCodes(INVESTOR_CODES);
		call("/api/v1/admin/reports").andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("NFR-SEC-07 beklenmeyen hata 500 genel mesaj döner, iç ayrıntı içermez")
	void beklenmeyenHata() throws Exception {
		call("/api/v1/probe/boom").andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.exception.code").value("9999"))
				.andExpect(content().string(not(containsString("gizli-ic-detay"))))
				.andExpect(content().string(not(containsString("IllegalStateException"))));
	}

	private ResultActions buy() throws Exception {
		return order(investor, OrderSide.BUY, instrumentId, 1);
	}

	private ResultActions call(String path) throws Exception {
		return mockMvc.perform(withToken(get(path), investor.token()));
	}

	private void setRole(RoleName role) throws Exception {
		mockMvc.perform(withToken(withBody(put("/api/v1/admin/users/" + investor.userId() + "/role"),
				"{\"role\": \"" + role + "\"}"), admin)).andExpect(status().isOk());
	}

	private void setInvestorCodes(List<String> codes) throws Exception {
		Long roleId = jdbcTemplate.queryForObject("SELECT id FROM roles WHERE name = 'INVESTOR'", Long.class);
		String list = codes.stream().map(code -> '"' + code + '"').collect(Collectors.joining(", "));
		mockMvc.perform(withToken(withBody(put("/api/v1/admin/roles/" + roleId + "/permissions"),
				"{\"permissions\": [" + list + "]}"), admin)).andExpect(status().isOk());
	}
}
