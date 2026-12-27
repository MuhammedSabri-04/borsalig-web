// P-13.3 – Uygulamanın kendi API belgesi
package com.muhammedsabri.agent.scenario;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;

final class Swagger {

	record Operation(String method, String path, List<String> queryNames) {

		@Override
		public String toString() {
			return method + " " + path;
		}
	}

	private Swagger() {
	}

	// Sadece /api/v1: test endpoint'leri canlıda yoktur (NFR-SEC-04).
	static List<Operation> read(World world) {
		// Belge ayrı istemciyle okunur, uzun cevabı senaryonun adımlarına girmez.
		Step step = world.client().observer().send(BorsaligClient.ANONYMOUS, "GET", "/v3/api-docs", null);
		List<Operation> operations = new ArrayList<>();
		for (Map.Entry<String, JsonNode> path : step.json().path("paths").properties()) {
			if (path.getKey().startsWith("/api/v1/")) {
				path.getValue().properties().forEach(operation -> operations.add(new Operation(
						operation.getKey().toUpperCase(), path.getKey(), queryNames(operation.getValue()))));
			}
		}
		// Boş belgeyle senaryo hiçbir şey denemeden yeşil olurdu.
		if (operations.isEmpty()) {
			throw new AgentException("Swagger'da endpoint bulunamadı, /v3/api-docs " + step.status() + " döndü");
		}
		return operations;
	}

	private static List<String> queryNames(JsonNode operation) {
		return operation.path("parameters").valueStream().filter(each -> each.path("in").asText().equals("query"))
				.map(each -> each.path("name").asText()).toList();
	}
}
