// P-10.6 – Duyuru adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.support.TradingIntegrationTest;

class AnnouncementControllerTest extends TradingIntegrationTest {

	private static final String ANNOUNCEMENTS = "/api/v1/announcements";
	// Diğer testlerin duyuruları 2026'dadır. Bu testinkiler hep listenin başında kalır.
	private static final LocalDateTime LATEST = LocalDateTime.of(2030, 1, 1, 10, 0);

	private Investor admin;
	private Investor manager;

	@BeforeEach
	void setUp() throws Exception {
		admin = account(RoleName.ADMIN, "100.00");
		manager = account(RoleName.MARKET_MANAGER, "100.00");
	}

	// ---- Listeleme ----

	@ParameterizedTest(name = "{0}")
	@EnumSource(RoleName.class)
	@DisplayName("FR-ANN-01 / NFR-API-04 duyuruları her rol sayfalı, yeniden eskiye ve yazarının adıyla görür")
	void listeleme(RoleName role) throws Exception {
		jdbcTemplate.update("UPDATE users SET display_name = 'Ayşe Yönetici' WHERE id = ?", admin.userId());
		Long oldest = add("Birinci", LATEST);
		Long newest = add("Üçüncü", LATEST.plusHours(1));
		Long sameTime = add("İkinci", LATEST);
		try {
			mockMvc.perform(withToken(get(ANNOUNCEMENTS + "?size=3"), registerAs(role))).andExpect(status().isOk())
					.andExpect(jsonPath("$.data.size").value(3))
					.andExpect(jsonPath("$.data.content[*].id",
							contains(newest.intValue(), sameTime.intValue(), oldest.intValue())))
					.andExpect(jsonPath("$.data.content[0].title").value("Üçüncü"))
					.andExpect(jsonPath("$.data.content[0].body").value("Deneme metni"))
					.andExpect(jsonPath("$.data.content[0].authorName").value("Ayşe Yönetici"))
					.andExpect(jsonPath("$.data.content[0].publishedAt").value("2030-01-01T11:00:00"))
					.andExpect(jsonPath("$.data.content[0].updatedAt").isEmpty());
		} finally {
			jdbcTemplate.update("DELETE FROM announcements WHERE author_id = ?", admin.userId());
		}
	}

	// ---- Yayınlama ----

	@Test
	@DisplayName("FR-ANN-02 Admin ve Piyasa Yöneticisi duyuru yayınlar, çok satırlı metin aynen döner")
	void yayinlama() throws Exception {
		for (Investor author : new Investor[] { admin, manager }) {
			send(author, null, "  Bakım  ", "Bu gece 23:00\\n\\tSite kapalı").andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").isNumber())
					.andExpect(jsonPath("$.data.title").value("Bakım"))
					.andExpect(jsonPath("$.data.body").value("Bu gece 23:00\n\tSite kapalı"))
					.andExpect(jsonPath("$.data.authorName").isNotEmpty())
					.andExpect(jsonPath("$.data.publishedAt").value("2026-12-21T10:00:00"))
					.andExpect(jsonPath("$.data.updatedAt").isEmpty());
			assertThat(count("announcements", "author_id = ?", author.userId())).isEqualTo(1);
		}
	}

	static Stream<Arguments> gecersizler() {
		return Stream.of(Arguments.of("title", "ab", "Metin"), Arguments.of("title", "a".repeat(101), "Metin"),
				Arguments.of("title", "Baş\\u0000lık", "Metin"), Arguments.of("body", "Başlık", "   "),
				Arguments.of("body", "Başlık", "a".repeat(2001)), Arguments.of("body", "Başlık", "Me\\u0000tin"));
	}

	@ParameterizedTest(name = "[{index}] {0}")
	@MethodSource("gecersizler")
	@DisplayName("FR-ANN-02 / FR-ANN-03 / NFR-API-05 kural dışı başlık ve metin 400 alır, doğru alanı gösterir")
	void gecersizAlan(String field, String title, String body) throws Exception {
		Long announcementId = add("Duran duyuru", LOGIN);

		for (Long id : new Long[] { null, announcementId }) {
			send(admin, id, title, body).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.exception.code").value("1002"))
					.andExpect(jsonPath("$.exception.message", hasSize(1)))
					.andExpect(jsonPath("$.exception.message[0].field").value(field));
		}
		assertThat(count("announcements", "author_id = ?", admin.userId())).isEqualTo(1);
		assertThat(count("announcements", "id = ? AND title = 'Duran duyuru' AND updated_at IS NULL", announcementId))
				.isEqualTo(1);
	}

	// ---- Düzenleme ve silme ----

	@Test
	@DisplayName("FR-ANN-03 başka bir yönetici de düzenler: updatedAt dolar, publishedAt ve yazar değişmez")
	void duzenleme() throws Exception {
		jdbcTemplate.update("UPDATE users SET display_name = 'Ayşe Yönetici' WHERE id = ?", admin.userId());
		Long announcementId = add("Eski başlık", LOGIN);
		clock.set(LOGIN.plusHours(2));

		send(manager, announcementId, "Yeni başlık", "Yeni metin").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.id").value(announcementId))
				.andExpect(jsonPath("$.data.title").value("Yeni başlık"))
				.andExpect(jsonPath("$.data.body").value("Yeni metin"))
				.andExpect(jsonPath("$.data.authorName").value("Ayşe Yönetici"))
				.andExpect(jsonPath("$.data.publishedAt").value("2026-12-21T10:00:00"))
				.andExpect(jsonPath("$.data.updatedAt").value("2026-12-21T12:00:00"));
	}

	@Test
	@DisplayName("FR-ANN-04 silinen duyuru kalmaz, yeniden silme ve düzenleme 404 alır")
	void silme() throws Exception {
		Long announcementId = add("Silinecek", LOGIN);

		remove(announcementId).andExpect(status().isOk()).andExpect(jsonPath("$.result").value(true));

		assertThat(count("announcements", "id = ?", announcementId)).isZero();
		remove(announcementId).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Duyuru bulunamadı"));
		send(admin, announcementId, "Başlık", "Metin").andExpect(status().isNotFound());
	}

	// ---- Yardımcılar ----

	private Long add(String title, LocalDateTime publishedAt) {
		return jdbcTemplate.queryForObject("""
				INSERT INTO announcements (author_id, title, body, published_at)
				VALUES (?, ?, 'Deneme metni', ?) RETURNING id""", Long.class, admin.userId(), title, publishedAt);
	}

	// id null ise yeni duyuru yayınlar, değilse o duyuruyu düzenler.
	private ResultActions send(Investor user, Long id, String title, String body) throws Exception {
		String json = "{\"title\": \"" + title + "\", \"body\": \"" + body + "\"}";
		return mockMvc.perform(withToken(
				withBody(id == null ? post(ANNOUNCEMENTS) : put(ANNOUNCEMENTS + "/" + id), json), user.token()));
	}

	private ResultActions remove(Long announcementId) throws Exception {
		return mockMvc.perform(withToken(delete(ANNOUNCEMENTS + "/" + announcementId), manager.token()));
	}
}
