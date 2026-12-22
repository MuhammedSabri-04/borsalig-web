// P-6.8 – Piyasa, sektör, varlık ve simülatör adreslerinin yetkileri
package com.muhammedsabri.integration.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.AuthIntegrationTest;

class MarketAuthorizationTest extends AuthIntegrationTest {

	private static final String MARKET = """
			{"code": "YETKI", "name": "Yetkisiz", "currency": "TRY", "openTime": "10:00", "closeTime": "18:00",
			 "commissionRate": 0.002, "weekendOpen": false, "active": true}""";
	private static final String SECTOR = """
			{"name": "Yetkisiz"}""";
	private static final String NEW_INSTRUMENT = """
			{"marketId": 1, "sectorId": 1, "symbol": "YETKI", "name": "Yetkisiz", "initialPrice": 1}""";
	private static final String INSTRUMENT = """
			{"name": "Yetkisiz", "sectorId": 1, "active": false}""";
	private static final String EVENT = """
			{"targetType": "MARKET", "targetId": 1, "percent": -5}""";

	// Gövdeler GEÇERLİDİR: gövde denetimi yetki denetiminden önce çalışır, geçersiz gövde 403 yerine 400 alırdı.
	static Stream<Arguments> yonetimAdresleri() {
		return Stream.of(
				Arguments.of(HttpMethod.POST, "/api/v1/admin/markets", MARKET),
				Arguments.of(HttpMethod.PUT, "/api/v1/admin/markets/1", MARKET),
				Arguments.of(HttpMethod.DELETE, "/api/v1/admin/markets/1", ""),
				Arguments.of(HttpMethod.POST, "/api/v1/admin/sectors", SECTOR),
				Arguments.of(HttpMethod.PUT, "/api/v1/admin/sectors/1", SECTOR),
				Arguments.of(HttpMethod.DELETE, "/api/v1/admin/sectors/1", ""),
				Arguments.of(HttpMethod.POST, "/api/v1/admin/instruments", NEW_INSTRUMENT),
				Arguments.of(HttpMethod.PUT, "/api/v1/admin/instruments/1", INSTRUMENT),
				Arguments.of(HttpMethod.DELETE, "/api/v1/admin/instruments/1", ""),
				Arguments.of(HttpMethod.GET, "/api/v1/admin/simulator", ""),
				Arguments.of(HttpMethod.POST, "/api/v1/admin/simulator/pause", ""),
				Arguments.of(HttpMethod.POST, "/api/v1/admin/simulator/resume", ""),
				Arguments.of(HttpMethod.POST, "/api/v1/admin/market-events", EVENT));
	}

	@ParameterizedTest(name = "{0} {1}")
	@MethodSource("yonetimAdresleri")
	@DisplayName("FR-MKT-13 / FR-SIM-11 / INV-08 yönetim adresi Yatırımcı ve İzleyici token'ıyla 403 alır")
	void yetkisizRoller(HttpMethod method, String path, String body) throws Exception {
		for (RoleName role : new RoleName[] { RoleName.INVESTOR, RoleName.VIEWER }) {
			mockMvc.perform(withToken(withBody(request(method, path), body), registerAs(role)))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"));
		}
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/api/v1/markets", "/api/v1/sectors", "/api/v1/instruments", "/api/v1/instruments/1",
			"/api/v1/instruments/1/prices" })
	@DisplayName("FR-MKT-01 … FR-MKT-05 okuma adresi giriş yapmış İzleyici'ye açıktır, tokensız 401 alır")
	void okumaAdresleri(String path) throws Exception {
		mockMvc.perform(withToken(get(path), registerAs(RoleName.VIEWER))).andExpect(status().isOk());
		mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
	}
}
