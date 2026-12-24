// P-10.6 – Rol ve yetki adresleri (API üzerinden, gerçek PostgreSQL ile)
package com.muhammedsabri.integration.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.text.IsBlankString.blankOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import com.muhammedsabri.dto.DtoRolePermissionsIU;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.service.IRoleService;
import com.muhammedsabri.support.TradingIntegrationTest;

// Yetki listesi İzleyici rolünde değiştirilir: başlangıçta tek kodu vardır (LEAGUE_READ).
class RoleControllerTest extends TradingIntegrationTest {

	private static final String ROLES = "/api/v1/admin/roles";

	@Autowired
	private IRoleService roleService;

	private String admin;
	private Long viewerId;

	@BeforeEach
	void setUp() throws Exception {
		admin = registerAs(RoleName.ADMIN);
		viewerId = roleId(RoleName.VIEWER);
	}

	// Rol-yetki eşlemesi bütün testlerin ortak verisi: her testten sonra seed'deki hâline döner.
	@AfterEach
	void restoreViewer() {
		roleService.updatePermissions(viewerId, new DtoRolePermissionsIU(List.of("LEAGUE_READ")));
	}

	@Test
	@DisplayName("FR-ROLE-01 dört rol yetkileriyle döner: 15, 10, 8 ve 1 kod, alfabetik")
	void roller() throws Exception {
		mockMvc.perform(withToken(get(ROLES), admin)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data[*].name", contains("ADMIN", "MARKET_MANAGER", "INVESTOR", "VIEWER")))
				.andExpect(jsonPath("$.data[0].permissions", hasSize(15)))
				.andExpect(jsonPath("$.data[1].permissions", hasSize(10)))
				.andExpect(jsonPath("$.data[2].permissions",
						contains("ALERT_MANAGE", "LEAGUE_CREATE", "LEAGUE_JOIN", "LEAGUE_READ", "ORDER_CANCEL", "ORDER_CREATE",
								"PORTFOLIO_READ", "WATCHLIST_MANAGE")))
				.andExpect(jsonPath("$.data[3].id").value(viewerId))
				.andExpect(jsonPath("$.data[3].permissions", contains("LEAGUE_READ")));
	}

	@Test
	@DisplayName("FR-ROLE-02 22 yetki kodu açıklamasıyla döner")
	void yetkiler() throws Exception {
		mockMvc.perform(withToken(get("/api/v1/admin/permissions"), admin)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data", hasSize(22)))
				.andExpect(jsonPath("$.data[0].code").value("USER_READ"))
				.andExpect(jsonPath("$.data[0].description").value("Kullanıcıları listeleme ve görüntüleme"))
				.andExpect(jsonPath("$.data[*].description", everyItem(not(blankOrNullString()))));
	}

	@Test
	@DisplayName("FR-ROLE-03 gönderilen liste rolün yeni listesi olur, aynı istek iki kez aynı sonucu verir, boş liste geçerlidir")
	void guncelleme() throws Exception {
		for (int i = 0; i < 2; i++) {
			update(viewerId, "REPORT_READ", "ORDER_CANCEL").andExpect(status().isOk())
					.andExpect(jsonPath("$.data.id").value(viewerId))
					.andExpect(jsonPath("$.data.name").value("VIEWER"))
					.andExpect(jsonPath("$.data.permissions", contains("ORDER_CANCEL", "REPORT_READ")));
			assertThat(codes(viewerId)).containsExactly("ORDER_CANCEL", "REPORT_READ");
		}
		update(viewerId).andExpect(status().isOk()).andExpect(jsonPath("$.data.permissions", hasSize(0)));
		assertThat(codes(viewerId)).isEmpty();
	}

	@Test
	@DisplayName("FR-ROLE-03 / NFR-API-05 bilinmeyen kod ve eksik liste permissions alanıyla 400, olmayan rol 404; liste değişmez")
	void guncellenemeyen() throws Exception {
		update(viewerId, "ORDER_CANCEL", "ORDER_DELETE").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.code").value("1002"))
				.andExpect(jsonPath("$.exception.message[0].field").value("permissions"));
		mockMvc.perform(withToken(withBody(put(ROLES + "/" + viewerId + "/permissions"), "{}"), admin))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.exception.message[0].field").value("permissions"));
		update(-1L, "ORDER_CANCEL").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.exception.message").value("Rol bulunamadı"));

		assertThat(codes(viewerId)).containsExactly("LEAGUE_READ");
	}

	@Test
	@DisplayName("FR-ROLE-05 Admin rolünden ROLE_MANAGE çıkarılamaz, 422 ve Admin'in listesi aynı kalır")
	void adminKilitlenmez() throws Exception {
		Long adminRoleId = roleId(RoleName.ADMIN);
		List<String> before = codes(adminRoleId);

		update(adminRoleId, "USER_READ").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.exception.message").value("Admin rolünden ROLE_MANAGE yetkisi çıkarılamaz"));

		assertThat(codes(adminRoleId)).isEqualTo(before).hasSize(15);
	}

	// İkisi de REPORT_READ ekler: ikinci istek birincinin eklediğini görmezse aynı satırı yeniden eklemeye çalışırdı.
	@Test
	@DisplayName("FR-ROLE-03 aynı anda iki kaydetmede ikisi de 200 alır, son gönderilen liste geçerli olur")
	void ayniAndaIkiKayit() throws Exception {
		late(() -> roleService.updatePermissions(viewerId, new DtoRolePermissionsIU(List.of("REPORT_READ", "USER_READ"))),
				() -> update(viewerId, "REPORT_READ", "ORDER_CANCEL")).andExpect(status().isOk());

		assertThat(codes(viewerId)).containsExactly("ORDER_CANCEL", "REPORT_READ");
	}

	// ---- Yardımcılar ----

	private ResultActions update(Long roleId, String... codes) throws Exception {
		String list = Stream.of(codes).map(code -> '"' + code + '"').collect(Collectors.joining(", "));
		return mockMvc.perform(withToken(
				withBody(put(ROLES + "/" + roleId + "/permissions"), "{\"permissions\": [" + list + "]}"), admin));
	}

	private Long roleId(RoleName role) {
		return jdbcTemplate.queryForObject("SELECT id FROM roles WHERE name = ?", Long.class, role.name());
	}

	private List<String> codes(Long roleId) {
		return jdbcTemplate.queryForList("""
				SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id
				WHERE rp.role_id = ? ORDER BY p.code""", String.class, roleId);
	}
}
