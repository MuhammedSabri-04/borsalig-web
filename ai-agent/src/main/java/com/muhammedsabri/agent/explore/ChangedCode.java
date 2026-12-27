// P-13.5 – Son yeşil commit'ten bu yana değişen uygulama kodu, P-13.9 – değişen sınıf
package com.muhammedsabri.agent.explore;

import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// diff: LLM'e verilecek metin. areas: değişen dosyaların gereksinim alanları ("TRD"), bilinmeyen dosya alan üretmez.
// note: diff neden alınamadı, alındıysa null.
public record ChangedCode(String diff, Set<String> areas, String note) {

	private static final String FILE_LINE = "+++ b/";
	private static final Pattern FILE_START = Pattern.compile("(?m)^(?=diff --git )");

	// Sınıf adında geçen kelime → alan. Sıra önemli: PriceAlertServiceImpl alarmdır, UserAdminServiceImpl yönetimdir.
	private static final Map<String, String> AREAS = new LinkedHashMap<>();
	static {
		AREAS.put("Alert", "ALR");
		AREAS.put("Watchlist", "WCH");
		AREAS.put("League", "LGE");
		AREAS.put("Order", "TRD");
		AREAS.put("Trade", "TRD");
		AREAS.put("Portfolio", "PRT");
		AREAS.put("Holding", "PRT");
		AREAS.put("Notification", "NTF");
		AREAS.put("Announcement", "ANN");
		AREAS.put("Report", "RPT");
		AREAS.put("Role", "ROLE");
		AREAS.put("Permission", "ROLE");
		AREAS.put("UserAdmin", "USR");
		AREAS.put("Simulator", "SIM");
		AREAS.put("Price", "SIM");
		AREAS.put("MarketEvent", "SIM");
		AREAS.put("Market", "MKT");
		AREAS.put("Instrument", "MKT");
		AREAS.put("Sector", "MKT");
		AREAS.put("Auth", "AUTH");
		AREAS.put("Jwt", "AUTH");
		AREAS.put("User", "AUTH");
	}

	public static ChangedCode none(String note) {
		return new ChangedCode("", Set.of(), note);
	}

	// repo: git deposunun klasörü. baseSha verilmediyse değişiklik bilinmez, hedefler sadece testlere bakılarak seçilir.
	public static ChangedCode since(Path repo, String baseSha) {
		String problem = Git.problemOf(baseSha);
		if (problem != null) {
			return none(problem);
		}
		Git.Output diff = Git.run(repo, "diff", "--no-color", "--no-ext-diff", "--unified=2", baseSha, "HEAD", "--",
				"src/main/java", "src/main/resources");
		return diff.error() == null ? of(diff.text()) : none(diff.error());
	}

	public static ChangedCode of(String diff) {
		return new ChangedCode(diff, areasOf(diff), null);
	}

	private static Set<String> areasOf(String diff) {
		Set<String> areas = new LinkedHashSet<>();
		List<String> files = diff.lines().filter(line -> line.startsWith(FILE_LINE)).toList();
		for (String file : files) {
			String area = areaOf(file.substring(file.lastIndexOf('/') + 1));
			if (area != null) {
				areas.add(area);
			}
		}
		return areas;
	}

	// Sınıfın gereksinim alanı ("TRD"), bilinmiyorsa null.
	public static String areaOf(String className) {
		return AREAS.entrySet().stream().filter(entry -> className.contains(entry.getKey())).map(Map.Entry::getValue)
				.findFirst().orElse(null);
	}

	// className: paketiyle birlikte. Silinen dosya değişmiş sayılmaz, ona test yazılamaz.
	public boolean touches(String className) {
		String file = FILE_LINE + "src/main/java/" + className.replace('.', '/') + ".java";
		return diff.lines().anyMatch(file::equals);
	}

	// LLM'e diff'in başı verilir. Verilen alanların dosyaları öne alınır, yoksa büyük bir değişiklikte ilgili dosya
	// kesilen kısımda kalırdı.
	public String diffStartingWith(Set<String> first) {
		return FILE_START.splitAsStream(diff)
				.sorted(Comparator.comparing(file -> Collections.disjoint(areasOf(file), first)))
				.collect(Collectors.joining());
	}
}
