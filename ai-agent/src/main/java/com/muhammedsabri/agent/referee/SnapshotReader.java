// P-13.2 – Denetlenecek durumu API'den okur
package com.muhammedsabri.agent.referee;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.BorsaligClient;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.api.World;
import com.muhammedsabri.agent.api.World.Investor;
import com.muhammedsabri.agent.referee.Snapshot.LeagueView;
import com.muhammedsabri.agent.referee.Snapshot.PortfolioView;

class SnapshotReader {

	// Okunamayan istek. Hakem buna göre karar verir: 5xx uygulamanın hatasıdır, diğeri denetimi yapılamaz kılar.
	static class ReadFailed extends RuntimeException {

		final transient Step step;

		ReadFailed(Step step) {
			super(step.toString());
			this.step = step;
		}
	}

	private final BorsaligClient client;
	private final List<Investor> investors;

	SnapshotReader(World world) {
		this.client = world.client().observer();
		this.investors = world.investors();
	}

	Snapshot read() {
		Map<Long, JsonNode> instruments = new HashMap<>();
		// Yönetici okur: pasif varlık ve piyasa da listede olsun, eski işlemler onlara ait olabilir.
		pages(World.ADMIN, "/api/v1/instruments?includeInactive=true").forEach(node -> instruments.put(id(node), node));
		Map<String, JsonNode> markets = new HashMap<>();
		get(World.ADMIN, "/api/v1/markets").forEach(node -> markets.put(node.path("code").asText(), node));

		List<PortfolioView> portfolios = new ArrayList<>();
		Map<Long, LeagueView> leagues = new TreeMap<>();
		for (Investor investor : investors) {
			for (JsonNode summary : portfoliosOf(investor)) {
				long id = id(summary);
				Long leagueId = summary.hasNonNull("leagueId") ? summary.path("leagueId").asLong() : null;
				portfolios.add(new PortfolioView(investor, id, leagueId, summary.hasNonNull("leftAt"),
						get(investor.name(), "/api/v1/portfolios/" + id),
						pages(investor.name(), "/api/v1/orders?status=PENDING&portfolioId=" + id),
						pages(investor.name(), "/api/v1/portfolios/" + id + "/trades?")));
				if (leagueId != null) {
					leagues.computeIfAbsent(leagueId, this::league);
				}
			}
		}
		return new Snapshot(instruments, markets, portfolios, leagues);
	}

	private JsonNode portfoliosOf(Investor investor) {
		Step step = client.send(investor.name(), "GET", "/api/v1/portfolios", null);
		// Yönetici denemede bu kullanıcıyı pasifleştirmiş (401) ya da rolünü değiştirmiş (403) olabilir. Bakılacak
		// portföyü yoktur. Herkese böyle dönen bozuk bir uygulama zaten World.start'ta durur.
		if (step.status() == 401 || step.status() == 403) {
			return step.data();
		}
		return dataOf(step);
	}

	private LeagueView league(long id) {
		List<JsonNode> ranking = new ArrayList<>();
		get(World.ADMIN, "/api/v1/leagues/" + id + "/ranking").forEach(ranking::add);
		return new LeagueView(id, get(World.ADMIN, "/api/v1/leagues/" + id), ranking);
	}

	// Sadece ilk sayfa okunsaydı 100'den fazla işlemde nakit hesabı tutmaz ve yanlış alarm çıkardı.
	private List<JsonNode> pages(String user, String path) {
		List<JsonNode> all = new ArrayList<>();
		int page = 0;
		int totalPages;
		do {
			JsonNode data = get(user, path + "&size=100&page=" + page++);
			data.path("content").forEach(all::add);
			totalPages = data.path("totalPages").asInt();
		} while (page < totalPages);
		return all;
	}

	private JsonNode get(String user, String path) {
		return dataOf(client.send(user, "GET", path, null));
	}

	private static JsonNode dataOf(Step step) {
		if (step.status() != 200) {
			throw new ReadFailed(step);
		}
		return step.data();
	}

	private static long id(JsonNode node) {
		return node.path("id").asLong();
	}
}
