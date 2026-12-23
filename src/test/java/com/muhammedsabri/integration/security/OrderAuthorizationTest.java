// P-7.7 – Emir ve portföy adreslerinde yetki ve sahiplik
package com.muhammedsabri.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

class OrderAuthorizationTest extends TradingIntegrationTest {

	// Kullanıcı kendi portföyünü ister: 403'ün nedeni sahiplik değil, yetki kodunun olmamasıdır.
	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "ADMIN", "MARKET_MANAGER", "VIEWER" })
	@DisplayName("FR-PRT-08 / INV-08 PORTFOLIO_READ yetkisi olmayan rol kendi portföyünü bile okuyamaz")
	void yetkisizRol(RoleName role) throws Exception {
		Investor user = account(role, "1000.00");

		for (String path : readPaths(user.portfolioId())) {
			mockMvc.perform(withToken(get(path), user.token())).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"));
		}
	}

	@Test
	@DisplayName("FR-PRT-06 / INV-07 başkasının portföy detayı ve işlem geçmişi 403 alır, listede görünmez")
	void baskasininPortfoyu() throws Exception {
		Investor ali = investor("1000.00");
		Investor veli = investor("2000.00");

		for (String path : List.of("/api/v1/portfolios/" + ali.portfolioId(),
				"/api/v1/portfolios/" + ali.portfolioId() + "/trades")) {
			mockMvc.perform(withToken(get(path), veli.token())).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"))
					.andExpect(jsonPath("$.data").doesNotExist());
			mockMvc.perform(withToken(get(path), ali.token())).andExpect(status().isOk());
		}
		mockMvc.perform(withToken(get("/api/v1/portfolios"), veli.token()))
				.andExpect(jsonPath("$.data.length()").value(1))
				.andExpect(jsonPath("$.data[0].id").value(veli.portfolioId()));
	}

	@Test
	@DisplayName("NFR-SEC-03 / INV-08 portföy adresleri tokensız 401 alır")
	void tokensiz() throws Exception {
		for (String path : readPaths(investor("1000.00").portfolioId())) {
			mockMvc.perform(get(path)).andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.exception.code").value("1005"));
		}
	}

	// Portföy kendisinin, istek geçerli: 403'ün tek nedeni yetki kodunun olmamasıdır.
	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "ADMIN", "MARKET_MANAGER", "VIEWER" })
	@DisplayName("FR-TRD-17 / INV-08 ORDER_CREATE yetkisi olmayan rol kendi portföyüne bile emir veremez")
	void yetkisizRolEmirVeremez(RoleName role) throws Exception {
		Investor user = account(role, "1000.00");

		order(user, OrderSide.BUY, openInstrument(), 1).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.exception.code").value("1006"));
		assertUntouched(user);
	}

	@Test
	@DisplayName("FR-TRD-16 / INV-07 başkasının portföyüne emir 403 alır; portföy değişmez, emir kaydı oluşmaz")
	void baskasininPortfoyuneEmir() throws Exception {
		Investor ali = investor("1000.00");
		Investor veli = investor("1000.00");
		Long instrumentId = openInstrument();

		order(veli, ali.portfolioId(), OrderSide.BUY, instrumentId, 1).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.exception.code").value("1006"))
				.andExpect(jsonPath("$.data").doesNotExist());
		assertUntouched(ali);
		assertUntouched(veli);
		// Aynı istek portföyün sahibinden gelince geçer.
		order(ali, OrderSide.BUY, instrumentId, 1).andExpect(status().isOk());
	}

	@Test
	@DisplayName("NFR-SEC-03 / INV-08 tokensız emir 401 alır")
	void tokensizEmir() throws Exception {
		Investor ali = investor("1000.00");

		mockMvc.perform(withBody(post("/api/v1/orders"), orderJson(ali.portfolioId(), OrderSide.BUY, openInstrument(), 1)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.exception.code").value("1005"));
		assertUntouched(ali);
	}

	private Long openInstrument() {
		return addInstrument(addMarket("00:00", "00:00", true), addSector());
	}

	private void assertUntouched(Investor investor) {
		assertThat(cash(investor.portfolioId())).isEqualTo("1000.00");
		assertThat(count("orders", "portfolio_id = ?", investor.portfolioId())).isZero();
	}

	private static List<String> readPaths(Long portfolioId) {
		return List.of("/api/v1/portfolios", "/api/v1/portfolios/" + portfolioId,
				"/api/v1/portfolios/" + portfolioId + "/trades");
	}
}
