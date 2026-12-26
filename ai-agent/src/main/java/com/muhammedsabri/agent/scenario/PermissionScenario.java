// P-13.3 – Sabit senaryo 9
package com.muhammedsabri.agent.scenario;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.World;

public class PermissionScenario implements FixedScenario {

	@Override
	public String name() {
		return "Yetkisiz ve girişsiz istekler";
	}

	@Override
	public List<String> rules() {
		return List.of("INV-08", "NFR-SEC-03", "NFR-SEC-05", "FR-ROLE-04");
	}

	@Override
	public int investors() {
		return 1;
	}

	@Override
	public void play(Stage stage) {
		// Tabloda olmayan endpoint denenmemiş demektir: yetki kontrolü unutulmuş yeni bir adres gözden kaçmasın.
		for (Swagger.Operation operation : Swagger.read(stage.world())) {
			stage.note(EndpointTable.find(operation.method(), operation.path()).isPresent(), "INV-08",
					"EndpointTable'da " + operation + " satırı var",
					"yok. requirements.md'deki yetkisiyle EndpointTable.ALL'a ekle: row(\"%s\", \"%s\", \"YETKİ_KODU\")"
							.formatted(operation.method(), operation.path()));
		}
		for (Endpoint endpoint : EndpointTable.ALL) {
			if (!endpoint.isOpen()) {
				stage.probe("NFR-SEC-03", 401, BorsaligClient.ANONYMOUS, endpoint.method(), endpoint.address(),
						endpoint.body());
			}
			if (endpoint.needsCode()) {
				EndpointTable.CODES_BY_USER.forEach((user, codes) -> {
					if (!codes.contains(endpoint.access())) {
						stage.probe("INV-08 / NFR-SEC-05", 403, user, endpoint.method(), endpoint.address(), endpoint.body());
					}
				});
			}
		}
		stage.audit();
		removedCodeWorksAtOnce(stage);
	}

	// FR-ROLE-04: yetki alınınca açık oturum da bir sonraki istekte 403 alır.
	private static void removedCodeWorksAtOnce(Stage stage) {
		long viewerRole = 0;
		for (JsonNode role : stage.act("FR-ROLE-01", 200, World.ADMIN, "GET", "/api/v1/admin/roles", null).data()) {
			if (role.path("name").asText().equals("VIEWER")) {
				viewerRole = role.path("id").asLong();
			}
		}
		String address = "/api/v1/admin/roles/" + viewerRole + "/permissions";
		try {
			stage.act("FR-ROLE-03", 200, World.ADMIN, "PUT", address, Map.of("permissions", List.of()));
			stage.act("FR-ROLE-04", 403, World.VIEWER, "GET", "/api/v1/leagues?scope=all", null);
		} finally {
			// Senaryo kırılsa da geri verilir, yoksa sonraki denemelerde İzleyici ligleri okuyamazdı.
			stage.world().client().send(World.ADMIN, "PUT", address,
					Map.of("permissions", EndpointTable.CODES_BY_USER.get(World.VIEWER)));
		}
		stage.act("FR-ROLE-04", 200, World.VIEWER, "GET", "/api/v1/leagues?scope=all", null);
	}
}
