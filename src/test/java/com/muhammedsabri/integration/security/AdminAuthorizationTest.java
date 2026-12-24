// P-10.6 – Yönetim, duyuru ve rapor adreslerinde yetki
package com.muhammedsabri.integration.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

class AdminAuthorizationTest extends TradingIntegrationTest {

	private static final String USERS = "/api/v1/admin/users";
	private static final String ROLES = "/api/v1/admin/roles";
	private static final String REPORTS = "/api/v1/admin/reports";
	private static final String ANNOUNCEMENTS = "/api/v1/announcements";
	private static final String ANNOUNCEMENT = "{\"title\": \"Başlık\", \"body\": \"Metin\"}";

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
	@DisplayName("FR-USR-08 / FR-ROLE-06 / INV-08 / NFR-SEC-05 Admin dışındaki roller 9 yönetim adresinde 403 alır")
	void yonetimAdresleri(RoleName role) throws Exception {
		Investor target = investor("100.00");

		assertForbidden(adminRequests(target.userId()), registerAs(role));

		assertThat(count("users", "id = ? AND active AND role_id = (SELECT id FROM roles WHERE name = 'INVESTOR')",
				target.userId())).isEqualTo(1);
		assertThat(count("role_permissions", "role_id = ?", viewerRoleId())).isEqualTo(1);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "INVESTOR", "VIEWER" })
	@DisplayName("FR-ANN-05 / FR-RPT-04 / INV-08 / NFR-SEC-05 Yatırımcı ve İzleyici duyuru yönetemez ve raporu göremez, 403")
	void duyuruVeRaporYetkisiz(RoleName role) throws Exception {
		Long announcementId = addAnnouncement();

		assertForbidden(announcementAndReportRequests(announcementId), registerAs(role));

		assertThat(count("announcements", "id = ? AND updated_at IS NULL", announcementId)).isEqualTo(1);
	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(value = RoleName.class, names = { "ADMIN", "MARKET_MANAGER" })
	@DisplayName("FR-ANN-02 / FR-ANN-03 / FR-ANN-04 / FR-RPT-01 Admin ve Piyasa Yöneticisi duyuru yönetir ve raporu görür, 200")
	void yetkiliRoller(RoleName role) throws Exception {
		String token = registerAs(role);

		for (MockHttpServletRequestBuilder request : announcementAndReportRequests(addAnnouncement())) {
			mockMvc.perform(withToken(request, token)).andExpect(status().isOk());
		}
	}

	@Test
	@DisplayName("NFR-SEC-03 / INV-08 bütün yönetim, duyuru ve rapor adresleri tokensız 401 alır")
	void tokensiz() throws Exception {
		List<MockHttpServletRequestBuilder> requests = Stream.of(adminRequests(investor("100.00").userId()),
				announcementAndReportRequests(addAnnouncement()), List.of(get(ANNOUNCEMENTS))).flatMap(List::stream).toList();

		for (MockHttpServletRequestBuilder request : requests) {
			mockMvc.perform(request).andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.exception.code").value("1005"));
		}
	}

	private void assertForbidden(List<MockHttpServletRequestBuilder> requests, String token) throws Exception {
		for (MockHttpServletRequestBuilder request : requests) {
			mockMvc.perform(withToken(request, token)).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.exception.code").value("1006"));
		}
	}

	private Long addAnnouncement() throws Exception {
		return jdbcTemplate.queryForObject("""
				INSERT INTO announcements (author_id, title, body, published_at) VALUES (?, 'Başlık', 'Metin', ?)
				RETURNING id""", Long.class, account(RoleName.ADMIN, "100.00").userId(), LOGIN);
	}

	private static List<MockHttpServletRequestBuilder> announcementAndReportRequests(Long announcementId) {
		return List.of(get(REPORTS), withBody(post(ANNOUNCEMENTS), ANNOUNCEMENT),
				withBody(put(ANNOUNCEMENTS + "/" + announcementId), ANNOUNCEMENT),
				delete(ANNOUNCEMENTS + "/" + announcementId));
	}

	private Long viewerRoleId() {
		return jdbcTemplate.queryForObject("SELECT id FROM roles WHERE name = 'VIEWER'", Long.class);
	}

	private List<MockHttpServletRequestBuilder> adminRequests(Long userId) {
		return List.of(get(ROLES), get("/api/v1/admin/permissions"),
				withBody(put(ROLES + "/" + viewerRoleId() + "/permissions"), "{\"permissions\": [\"ROLE_MANAGE\"]}"),
				get(USERS), get(USERS + "/" + userId), withBody(post(USERS), """
				{"email": "%s", "password": "%s", "displayName": "Ali", "role": "ADMIN"}""".formatted(newEmail(), PASSWORD)),
				withBody(put(USERS + "/" + userId + "/role"), "{\"role\": \"ADMIN\"}"),
				withBody(put(USERS + "/" + userId + "/active"), "{\"active\": false}"), delete(USERS + "/" + userId));
	}
}
