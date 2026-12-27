// P-13.3 – Yetki tablosunun gereksinimlerle karşılaştırılması
package com.muhammedsabri.agent.scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.muhammedsabri.agent.api.Json;
import com.muhammedsabri.agent.api.World;

class EndpointTableTest {

	private static final Pattern CODE = Pattern.compile("`([A-Z_]+)`");

	@Test
	@DisplayName("INV-08 rollerin yetkileri requirements.md'deki rol tablosuyla aynıdır")
	void rolesMatchRequirements() throws Exception {
		String document = Files.readString(Path.of("../docs/requirements.md"));
		String table = document.substring(document.indexOf("| Yetki kodu | Admin |"));
		table = table.substring(0, table.indexOf("\n\n") < 0 ? table.indexOf("\r\n\r\n") : table.indexOf("\n\n"));

		List<String> columns = List.of(World.ADMIN, World.MANAGER, EndpointTable.INVESTOR, World.VIEWER);
		Map<String, Set<String>> expected = new HashMap<>();
		columns.forEach(user -> expected.put(user, new HashSet<>()));
		// İlk iki satır başlık ve çizgi.
		table.lines().skip(2).map(line -> line.split("\\|")).forEach(cells -> {
			List<String> codes = CODE.matcher(cells[1]).results().map(match -> match.group(1)).toList();
			for (int i = 0; i < columns.size(); i++) {
				if (cells[i + 2].contains("✓")) {
					expected.get(columns.get(i)).addAll(codes);
				}
			}
		});

		assertEquals(22, expected.values().stream().flatMap(Set::stream).distinct().count(), "FR-ROLE-02: 22 kod");
		assertEquals(expected, EndpointTable.CODES_BY_USER);
	}

	@Test
	@DisplayName("INV-08 her yetki kodu en az bir endpoint'te denenir, tabloda bilinmeyen kod yoktur")
	void everyCodeIsTried() {
		Set<String> codes = new HashSet<>();
		EndpointTable.CODES_BY_USER.values().forEach(codes::addAll);
		Set<String> used = new HashSet<>();
		EndpointTable.ALL.stream().filter(Endpoint::needsCode).forEach(endpoint -> used.add(endpoint.access()));
		assertEquals(codes, used);
	}

	@Test
	@DisplayName("NFR-SEC-03 girişsiz açık olan sadece kayıt ve giriştir")
	void onlyTwoAreOpen() {
		assertEquals(List.of("POST /api/v1/auth/register", "POST /api/v1/auth/login"),
				EndpointTable.ALL.stream().filter(Endpoint::isOpen).map(Endpoint::toString).toList());
	}

	@Test
	@DisplayName("NFR-API-09 tabloda her endpoint bir kez yazılır, örnek gövdeler geçerli JSON'dır")
	void rowsAreValid() {
		assertEquals(EndpointTable.ALL.size(), EndpointTable.ALL.stream().map(Endpoint::toString).distinct().count());
		for (Endpoint endpoint : EndpointTable.ALL) {
			assertTrue(endpoint.body() == null || Json.parse(endpoint.body()).isObject(), endpoint + " " + endpoint.body());
		}
	}

	@Test
	@DisplayName("INV-08 adresteki bütün id'ler var olmayan id ile doldurulur: başkasının kaydına dokunulmaz")
	void usesMissingIds() {
		assertEquals("/api/v1/leagues/999999999/members/999999999",
				EndpointTable.find("DELETE", "/api/v1/leagues/{id}/members/{userId}").orElseThrow().address());
		assertEquals("/api/v1/orders?portfolioId=999999999",
				EndpointTable.find("GET", "/api/v1/orders").orElseThrow().address());
	}
}
