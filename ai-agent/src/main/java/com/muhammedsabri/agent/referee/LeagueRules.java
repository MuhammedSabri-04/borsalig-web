// P-13.2 – Lig kuralları: INV-04 eşit başlangıç, INV-05 sıralama
package com.muhammedsabri.agent.referee;

import static com.muhammedsabri.agent.referee.Snapshot.number;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.JsonNode;
import com.muhammedsabri.agent.referee.Snapshot.LeagueView;
import com.muhammedsabri.agent.referee.Snapshot.PortfolioView;

final class LeagueRules {

	private LeagueRules() {
	}

	// previous: aynı ligin bir önceki denetimdeki hâli, ilk kez görülüyorsa null.
	static void check(LeagueView league, LeagueView previous, List<PortfolioView> portfolios, Findings findings) {
		checkEqualStart(league, previous, portfolios, findings);
		checkOrder(league, findings);
		for (PortfolioView portfolio : portfolios) {
			checkMember(league, portfolio, findings);
		}
	}

	// INV-04 madde 2 (katılınca nakit = başlangıç, pozisyon yok) ayrıca yazılmaz: işlemi olmayan portföyde bunu
	// INV-01 ve INV-02'deki korunum hesapları zaten arar.
	private static void checkEqualStart(LeagueView league, LeagueView previous, List<PortfolioView> portfolios,
			Findings findings) {
		BigDecimal start = number(league.detail(), "startingBalance");
		for (PortfolioView portfolio : portfolios) {
			findings.equal("INV-04", portfolio.name() + " başlangıç bakiyesi (lig " + league.id() + ")", start,
					number(portfolio.detail(), "startingBalance"));
		}
		if (league.is("PENDING")) {
			for (JsonNode row : league.ranking()) {
				findings.equal("INV-04", "Başlamamış lig " + league.id() + ", " + nameOf(row) + " toplamı", start,
						number(row, "totalValue"));
			}
		}
		// Önceki denetimde lig başlamışsa üye sayısı sadece azalabilir (ayrılma).
		if (previous != null && !previous.is("PENDING") && !league.is("PENDING")) {
			Set<Long> joined = memberIds(league);
			joined.removeAll(memberIds(previous));
			findings.require(joined.isEmpty(), "INV-04", "Başlamış lig " + league.id() + " yeni üye almaz",
					"yeni üye id " + joined);
		}
	}

	private static void checkOrder(LeagueView league, Findings findings) {
		String name = "Lig " + league.id();
		for (int i = 0; i < league.ranking().size(); i++) {
			JsonNode row = league.ranking().get(i);
			findings.require(row.path("rank").asInt() == i + 1, "INV-05", name + " sırası " + (i + 1),
					row.path("rank").asText());
			if (i == 0) {
				continue;
			}
			JsonNode above = league.ranking().get(i - 1);
			int difference = number(above, "totalValue").compareTo(number(row, "totalValue"));
			boolean joinedFirst = !joinedAt(above).isAfter(joinedAt(row));
			findings.require(difference > 0 || difference == 0 && joinedFirst, "INV-05",
					name + ": büyük toplam üstte, eşitlikte önce katılan üstte",
					"%s %s (%s), altında %s %s (%s)".formatted(nameOf(above), above.path("totalValue").asText(),
							joinedAt(above), nameOf(row), row.path("totalValue").asText(), joinedAt(row)));
		}
	}

	private static void checkMember(LeagueView league, PortfolioView portfolio, Findings findings) {
		String name = portfolio.owner().name() + " lig " + league.id() + " sıralamasında";
		Optional<JsonNode> row = league.ranking().stream()
				.filter(each -> each.path("userId").asLong() == portfolio.owner().userId()).findFirst();
		if (portfolio.left()) {
			findings.require(row.isEmpty(), "INV-05", name + " yok (ligden ayrıldı)", "var");
			return;
		}
		findings.require(row.isPresent(), "INV-05", name + " var", "yok");
		// Biten ligde aranmaz: sıralama sabitlenir, portföy güncel fiyatla değişmeye devam eder.
		// INV-05 madde 3 de aynı karşılaştırmadır, tek hata iki kez yazılmasın diye INV-03 adıyla raporlanır.
		if (row.isPresent() && !league.is("FINISHED")) {
			findings.equal("INV-03", name + " toplamı (portföydeki)", number(portfolio.detail(), "totalValue"),
					number(row.get(), "totalValue"));
		}
	}

	private static Set<Long> memberIds(LeagueView league) {
		return league.detail().path("members").valueStream().map(member -> member.path("userId").asLong())
				.collect(Collectors.toSet());
	}

	private static LocalDateTime joinedAt(JsonNode row) {
		return LocalDateTime.parse(row.path("joinedAt").asText());
	}

	private static String nameOf(JsonNode row) {
		return row.path("displayName").asText();
	}
}
