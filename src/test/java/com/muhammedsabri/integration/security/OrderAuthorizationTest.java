// P-7.7 – Portföy adreslerinde yetki ve sahiplik
package com.muhammedsabri.integration.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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

	private static List<String> readPaths(Long portfolioId) {
		return List.of("/api/v1/portfolios", "/api/v1/portfolios/" + portfolioId,
				"/api/v1/portfolios/" + portfolioId + "/trades");
	}
}
