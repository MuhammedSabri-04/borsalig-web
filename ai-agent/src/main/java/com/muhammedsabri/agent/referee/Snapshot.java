// P-13.2 – Denetim anında API'nin gösterdiği durum
package com.muhammedsabri.agent.referee;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.AgentException;
import com.muhammedsabri.agent.api.World.Investor;

// instruments id ile, markets kod ile, leagues id ile aranır.
record Snapshot(Map<Long, JsonNode> instruments, Map<String, JsonNode> markets, List<PortfolioView> portfolios,
		Map<Long, LeagueView> leagues) {

	// leagueId kişisel portföyde null. left: sahibi ligden ayrılmış.
	record PortfolioView(Investor owner, long id, Long leagueId, boolean left, JsonNode detail, List<JsonNode> pending,
			List<JsonNode> trades) {

		String name() {
			return owner.name() + " portföy " + id;
		}
	}

	record LeagueView(long id, JsonNode detail, List<JsonNode> ranking) {

		boolean is(String status) {
			return status.equals(detail.path("status").asText());
		}
	}

	// Eksik alan 0 sayılmaz: 0 bazı kurallara uyar ve kaybolan bir alan "hata yok" sonucu verirdi.
	static BigDecimal number(JsonNode node, String field) {
		JsonNode value = node.path(field);
		if (!value.isNumber()) {
			throw new AgentException("Denetim yapılamadı, cevapta " + field + " sayısı yok: " + node);
		}
		return value.decimalValue();
	}

	static BigDecimal sum(List<JsonNode> nodes, String field) {
		return nodes.stream().map(node -> number(node, field)).reduce(BigDecimal.ZERO, BigDecimal::add);
	}
}
