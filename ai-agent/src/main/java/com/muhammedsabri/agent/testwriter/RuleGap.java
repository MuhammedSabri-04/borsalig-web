// P-13.9 – Kabul kriterinin hiçbir testin denemediği parçası
package com.muhammedsabri.agent.testwriter;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import com.muhammedsabri.agent.analysis.MissingTests;
import com.muhammedsabri.agent.explore.Requirements;

// quote: kriterdeki cümle. missing: LLM'e göre denenmeyen durum, bilinmiyorsa boş.
public record RuleGap(String requirement, String quote, String missing) implements Gap {

	// Önce numarası hiçbir testte geçmeyenler (Java saydı), sonra LLM'in önerileri. Gereksinim başına bir boşluk. NFR'ler ve
	// INV'ler tek bir API testiyle kapanacak kurallar değildir.
	public static List<RuleGap> from(MissingTests missing, Requirements requirements) {
		Set<String> seen = new HashSet<>();
		Stream<RuleGap> untested = missing.untested().stream().map(title -> title.split(" ")[0])
				.map(no -> new RuleGap(no, requirements.find(no).criterion(), "Bu gereksinimin hiç testi yok"));
		Stream<RuleGap> suggested = missing.gaps().stream().map(gap -> new RuleGap(gap.requirement(), gap.quote(), gap.missing()));
		return Stream.concat(untested, suggested)
				.filter(gap -> gap.requirement().startsWith("FR-") && seen.add(gap.requirement())).toList();
	}

	// "FR-LGE-23" → "FrLge23Api".
	@Override
	public String testName() {
		String[] parts = requirement.split("-");
		return "Fr" + parts[1].charAt(0) + parts[1].substring(1).toLowerCase(Locale.ROOT) + parts[2] + "Api";
	}

	@Override
	public String closedBy(ExamResult result) {
		return requirement + ": " + (missing.isEmpty() ? quote : missing);
	}

	@Override
	public String toString() {
		return requirement + ": \"" + quote + "\"" + (missing.isEmpty() ? "" : " – " + missing);
	}
}
