// P-5.10 – Rol ve yetki kodu denetimi (değişiklikler aynı token'la denenir)
package com.muhammedsabri.integration.security;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.support.AuthIntegrationTest;

// Token her testte bir kez, başta alınır. Sonraki bütün istekler aynı token'la gider.
class AuthorizationTest extends AuthIntegrationTest {

	private static final String ORDER = "/api/v1/probe/order";
	private static final String REPORT = "/api/v1/probe/report";

	private String email;
	private String token;

	@BeforeEach
	void registerInvestor() throws Exception {
		email = newEmail();
		token = register(email);
	}

	// Rol-yetki eşlemesi bütün testlerin ortak verisi: her testten sonra seed'deki hâline döner.
	@AfterEach
	void restoreInvestorPermissions() {
		grantToInvestor("ORDER_CREATE");
		revokeFromInvestor("REPORT_READ");
	}

	@Test
	@DisplayName("INV-08 emir yetkisi olan Yatırımcı 200 alır")
	void yatirimciYetkili() throws Exception {
		call(ORDER).andExpect(status().isOk());
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "VIEWER", "ADMIN", "MARKET_MANAGER" })
	@DisplayName("INV-08 / NFR-API-02 emir yetkisi olmayan rol ApiError gövdeli 403 alır")
	void yetkisizRol(String role) throws Exception {
		setRole(role);

		call(ORDER).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403))
				.andExpect(jsonPath("$.exception.code").value("1006"))
				.andExpect(jsonPath("$.exception.message").value("Bu işlem için yetkiniz yok"))
				.andExpect(jsonPath("$.exception.path").value(ORDER));
	}

	@Test
	@DisplayName("FR-ROLE-04 yetki rolden alınınca aynı token 403, geri verilince 200 alır")
	void yetkiDegisikligiHemenEtkili() throws Exception {
		call(ORDER).andExpect(status().isOk());

		revokeFromInvestor("ORDER_CREATE");
		call(ORDER).andExpect(status().isForbidden());
		// Mobil 403'ten sonra menüsünü bu listeyle yeniler.
		call("/api/v1/users/me").andExpect(jsonPath("$.data.permissions", not(hasItem("ORDER_CREATE"))));

		grantToInvestor("ORDER_CREATE");
		call(ORDER).andExpect(status().isOk());
	}

	@Test
	@DisplayName("FR-USR-04 kullanıcının rolü değişince aynı token bir sonraki istekte yeni rolle çalışır")
	void rolDegisikligiHemenEtkili() throws Exception {
		call(ORDER).andExpect(status().isOk());

		setRole("VIEWER");
		call(ORDER).andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("NFR-SEC-08 yetki rol adına değil koda bağlıdır: Yatırımcı'ya REPORT_READ verilince rapor açılır")
	void yetkiKodaBagli() throws Exception {
		call(REPORT).andExpect(status().isForbidden());

		grantToInvestor("REPORT_READ");
		call(REPORT).andExpect(status().isOk());

		revokeFromInvestor("REPORT_READ");
		call(REPORT).andExpect(status().isForbidden());
	}

	@Test
	@DisplayName("NFR-SEC-07 beklenmeyen hata 500 genel mesaj döner, iç ayrıntı içermez")
	void beklenmeyenHata() throws Exception {
		call("/api/v1/probe/boom").andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.exception.code").value("9999"))
				.andExpect(content().string(not(containsString("gizli-ic-detay"))))
				.andExpect(content().string(not(containsString("IllegalStateException"))));
	}

	private ResultActions call(String path) throws Exception {
		return mockMvc.perform(withToken(get(path), token));
	}

	// Yönetim endpoint'leri Faz 8'de. Admin'in yapacağı değişiklik burada doğrudan veritabanında yapılır.
	private void setRole(String role) {
		jdbcTemplate.update("UPDATE users SET role_id = (SELECT id FROM roles WHERE name = ?) WHERE email = ?", role,
				email);
	}

	private void grantToInvestor(String code) {
		jdbcTemplate.update("""
				INSERT INTO role_permissions (role_id, permission_id)
				SELECT r.id, p.id FROM roles r, permissions p WHERE r.name = 'INVESTOR' AND p.code = ?
				ON CONFLICT DO NOTHING""", code);
	}

	private void revokeFromInvestor(String code) {
		jdbcTemplate.update("""
				DELETE FROM role_permissions
				WHERE role_id = (SELECT id FROM roles WHERE name = 'INVESTOR')
				  AND permission_id = (SELECT id FROM permissions WHERE code = ?)""", code);
	}
}
