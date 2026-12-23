// P-8.7 – Lig adreslerinde yetki
package com.muhammedsabri.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

class LeagueAuthorizationTest extends TradingIntegrationTest {

	private static final String LEAGUES = "/api/v1/leagues";

	// Ligi yatırımcıyken kurar, birine üye olur, sonra rolü değişir: istekler geçerlidir, eksik olan sadece yetki kodudur.
	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "ADMIN", "MARKET_MANAGER", "VIEWER" })
	@DisplayName("FR-LGE-20 / INV-08 / NFR-SEC-05 lig yetkisi olmayan rol kendi ligini bile yönetemez, lige katılamaz ve ayrılamaz")
	void yetkisizRol(RoleName role) throws Exception {
		Investor user = investor("100.00");
		Investor other = investor("100.00");
		Long leagueId = createLeague(user, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		Long joined = createLeague(other, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		Long open = createLeague(other, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		join(user, inviteCode(joined)).andExpect(status().isOk());
		join(other, inviteCode(leagueId)).andExpect(status().isOk());
		changeRole(user, role);

		for (MockHttpServletRequestBuilder request : writeRequests(leagueId, other.userId(), inviteCode(open), joined)) {
			mockMvc.perform(withToken(request, user.token())).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"));
		}
		assertThat(count("leagues", "owner_id = ? AND name = 'Deneme Ligi'", user.userId())).isEqualTo(1);
		assertThat(count("league_members", "league_id = ?", leagueId)).isEqualTo(2);
		assertThat(count("league_members", "user_id = ?", user.userId())).isEqualTo(2);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(RoleName.class)
	@DisplayName("FR-LGE-10 / FR-LGE-11 / FR-LGE-12 dört rol de ligleri ve sıralamayı görür")
	void herkesGorur(RoleName role) throws Exception {
		Long leagueId = createLeague(investor("100.00"), LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");
		Investor user = account(role, "100.00");

		for (String path : readPaths(leagueId)) {
			mockMvc.perform(withToken(get(path), user.token())).andExpect(status().isOk());
		}
	}

	@Test
	@DisplayName("NFR-SEC-03 / INV-08 bütün lig adresleri tokensız 401 alır")
	void tokensiz() throws Exception {
		Investor owner = investor("100.00");
		Long leagueId = createLeague(owner, LOGIN.plusHours(1), LOGIN.plusHours(2), "BIST");

		for (MockHttpServletRequestBuilder request : writeRequests(leagueId, owner.userId(), inviteCode(leagueId), leagueId)) {
			mockMvc.perform(request).andExpect(status().isUnauthorized());
		}
		for (String path : readPaths(leagueId)) {
			mockMvc.perform(get(path)).andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.exception.code").value("1005"));
		}
	}

	private static List<MockHttpServletRequestBuilder> writeRequests(Long leagueId, Long memberUserId, String openCode,
			Long joinedLeagueId) {
		String body = leagueJson("Yeni Ad", "50000", "2026-12-22T10:00:00", "2026-12-23T10:00:00", "BIST");
		return List.of(withBody(post(LEAGUES), body), withBody(put(LEAGUES + "/" + leagueId), body),
				delete(LEAGUES + "/" + leagueId + "/members/" + memberUserId), delete(LEAGUES + "/" + leagueId),
				withBody(post(LEAGUES + "/join"), joinJson(openCode)), post(LEAGUES + "/" + joinedLeagueId + "/leave"));
	}

	private static List<String> readPaths(Long leagueId) {
		return List.of(LEAGUES, LEAGUES + "?scope=all", LEAGUES + "/" + leagueId, LEAGUES + "/" + leagueId + "/ranking");
	}
}
