// P-13.2 – INV-06: kapalı piyasada ve biten ligde işlem olmaz
package com.muhammedsabri.agent.referee;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.api.Step;
import com.muhammedsabri.agent.referee.Snapshot.LeagueView;
import com.muhammedsabri.agent.referee.Snapshot.PortfolioView;

// Tek bir okumaya bakarak anlaşılmaz, önceki denetimleri hatırlar: hangi işlem yeni, lig bittiğinde durum neydi.
class TradingRules {

	private static final String PROCESS_PENDING = "/api/test/orders/process-pending";
	private static final Pattern FINISH = Pattern.compile("/api/test/leagues/(\\d+)/finish");

	private final Set<Long> seenTrades = new HashSet<>();
	private final Set<Long> settledLeagues = new HashSet<>();
	private final Map<Long, String> finalRankings = new HashMap<>();
	private final Map<Long, Integer> finalTradeCounts = new HashMap<>();

	void check(List<Step> steps, Snapshot previous, Snapshot now, Findings findings) {
		for (Step step : steps) {
			Matcher finish = FINISH.matcher(step.path());
			if (step.status() == 200 && finish.matches()) {
				settledLeagues.add(Long.valueOf(finish.group(1)));
			}
		}
		for (PortfolioView portfolio : now.portfolios()) {
			LeagueView league = portfolio.leagueId() == null ? null : now.leagues().get(portfolio.leagueId());
			checkNewTrades(portfolio, league, now, findings);
			if (league != null && settledLeagues.contains(league.id())) {
				checkSettled(portfolio, league, findings);
			}
		}
		if (previous != null) {
			checkOrdersInFinishedLeague(steps, previous, findings);
		}
		if (justProcessed(steps)) {
			checkNothingLeftWaiting(now, findings);
		}
		now.leagues().values().stream().filter(league -> settledLeagues.contains(league.id()))
				.forEach(league -> checkFinalRanking(league, findings));
	}

	// Her işleme bir kez, ilk görüldüğünde bakılır: piyasa saatleri sonradan değiştirilirse eski işlemler yanlış alarm
	// vermesin.
	private void checkNewTrades(PortfolioView portfolio, LeagueView league, Snapshot now, Findings findings) {
		for (JsonNode trade : portfolio.trades()) {
			if (!seenTrades.add(trade.path("id").asLong())) {
				continue;
			}
			String name = portfolio.name() + " " + trade.path("symbol").asText() + " işlemi";
			LocalDateTime executedAt = LocalDateTime.parse(trade.path("executedAt").asText());
			JsonNode instrument = now.instruments().get(trade.path("instrumentId").asLong());
			JsonNode market = instrument == null ? null : now.markets().get(instrument.path("marketCode").asText());
			findings.require(market != null && isOpen(market, executedAt), "INV-06", name + " piyasa açıkken yapılır",
					market == null ? "varlığın piyasası bulunamadı" : executedAt + ", " + hoursOf(market));
			if (league != null) {
				String endAt = league.detail().path("endAt").asText();
				findings.require(executedAt.isBefore(LocalDateTime.parse(endAt)), "INV-06",
						name + " lig bitmeden (" + endAt + ") yapılır", executedAt.toString());
			}
		}
	}

	// FR-SIM-01: açılış anı dahil, kapanış anı hariç. Açılış = kapanış ise gün boyu açık.
	static boolean isOpen(JsonNode market, LocalDateTime at) {
		boolean weekend = at.getDayOfWeek() == DayOfWeek.SATURDAY || at.getDayOfWeek() == DayOfWeek.SUNDAY;
		if (weekend && !market.path("weekendOpen").asBoolean()) {
			return false;
		}
		LocalTime open = LocalTime.parse(market.path("openTime").asText());
		LocalTime close = LocalTime.parse(market.path("closeTime").asText());
		LocalTime time = at.toLocalTime();
		return open.equals(close) || !time.isBefore(open) && time.isBefore(close);
	}

	// Bitirme işi çalıştıktan sonra: bekleyen emir kalmaz, yeni işlem olmaz. Süresi dolmuş ama henüz bitirilmemiş ligde
	// emirler beklemeye devam eder (FR-TRD-24), bu yüzden durumun FINISHED görünmesi yetmez.
	private void checkSettled(PortfolioView portfolio, LeagueView league, Findings findings) {
		findings.require(portfolio.pending().isEmpty(), "INV-06",
				portfolio.name() + " biten ligde (" + league.id() + ") bekleyen emir tutmaz",
				portfolio.pending().size() + " bekleyen emir");
		int count = portfolio.trades().size();
		int finalCount = finalTradeCounts.computeIfAbsent(portfolio.id(), id -> count);
		findings.require(count == finalCount, "INV-06",
				portfolio.name() + " işlem sayısı lig bittikten sonra " + finalCount, String.valueOf(count));
	}

	// Lig önceki denetimde de bitmişse bu adımdaki emir reddedilmeliydi. Önceki duruma bakılır: emir verilip hemen
	// ardından lig bitirildiyse emir doğru kabul edilmiştir.
	private void checkOrdersInFinishedLeague(List<Step> steps, Snapshot previous, Findings findings) {
		for (Step step : steps) {
			if (!step.method().equals("POST") || !step.path().equals("/api/v1/orders") || step.status() != 200) {
				continue;
			}
			long portfolioId = step.data().path("portfolioId").asLong();
			boolean finished = previous.portfolios().stream()
					.anyMatch(portfolio -> portfolio.id() == portfolioId && portfolio.leagueId() != null
							&& previous.leagues().get(portfolio.leagueId()).is("FINISHED"));
			findings.require(!finished, "INV-06", "Biten ligin portföyüyle (" + portfolioId + ") emir 422 alır",
					"200, " + step.data().path("status").asText());
		}
	}

	// Son değişiklik "bekleyen emirleri işlet" ise açık piyasada bekleyen emir kalmamalıdır. Ardından başka bir istek
	// atıldıysa bakılmaz: saat ilerletilip piyasa sonradan açılmış olabilir.
	private static boolean justProcessed(List<Step> steps) {
		List<Step> changes = steps.stream().filter(step -> !step.method().equals("GET")).toList();
		return !changes.isEmpty() && changes.getLast().path().equals(PROCESS_PENDING) && changes.getLast().status() == 200;
	}

	private static void checkNothingLeftWaiting(Snapshot now, Findings findings) {
		for (PortfolioView portfolio : now.portfolios()) {
			if (portfolio.leagueId() != null && !now.leagues().get(portfolio.leagueId()).is("ACTIVE")) {
				continue;
			}
			for (JsonNode order : portfolio.pending()) {
				JsonNode instrument = now.instruments().get(order.path("instrumentId").asLong());
				boolean open = instrument != null
						&& now.markets().get(instrument.path("marketCode").asText()).path("open").asBoolean();
				findings.require(!open, "INV-06", portfolio.name() + " " + order.path("symbol").asText()
						+ " emri piyasa açılıp işletilince gerçekleşir veya reddedilir", "hâlâ PENDING");
			}
		}
	}

	// INV-05 madde 5: biten ligin sıralaması fiyat değişse de aynı kalır (FR-LGE-16).
	private void checkFinalRanking(LeagueView league, Findings findings) {
		StringBuilder ranking = new StringBuilder();
		league.ranking().forEach(row -> ranking.append(row.path("rank").asText()).append(". ")
				.append(row.path("displayName").asText()).append(' ')
				.append(Snapshot.number(row, "totalValue").stripTrailingZeros().toPlainString()).append("; "));
		String finalRanking = finalRankings.computeIfAbsent(league.id(), id -> ranking.toString());
		findings.require(finalRanking.contentEquals(ranking), "INV-05",
				"Biten lig " + league.id() + " sıralaması sabit: " + finalRanking, ranking.toString());
	}

	private static String hoursOf(JsonNode market) {
		return "%s %s–%s".formatted(market.path("code").asText(), market.path("openTime").asText(),
				market.path("closeTime").asText());
	}
}
