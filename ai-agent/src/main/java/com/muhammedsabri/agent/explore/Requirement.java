// P-13.5 – requirements.md'deki bir gereksinim
package com.muhammedsabri.agent.explore;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// access: tablodaki "Yetki" hücresi, related: "İlgili" hücresi. INV'lerde ikisi de boş.
public record Requirement(String no, String title, String access, String criterion, String related) {

	private static final String PERMISSION_RULE = "INV-08";
	private static final Pattern CODE = Pattern.compile("`([A-Z_]+)`");
	private static final Set<String> INVESTOR_CODES = Set.of("ORDER_CREATE", "ORDER_CANCEL", "PORTFOLIO_READ",
			"LEAGUE_CREATE", "LEAGUE_JOIN", "LEAGUE_READ", "WATCHLIST_MANAGE", "ALERT_MANAGE");

	// "FR-TRD-01" → "TRD", "INV-01" → "INV".
	public String area() {
		String[] parts = no.split("-");
		return parts[parts.length - 2];
	}

	// Ajanın deneyebildiği: yatırımcının ya da girişsiz kullanıcının yaptığı işler ve INV'ler. Yönetim işleri denenmez,
	// çünkü hazır hesaplar keşifte sadece okur. NFR'ler tek tek istekle sınanacak kurallar değildir.
	public boolean isExplorable() {
		if (no.startsWith("INV-")) {
			return !no.equals(PERMISSION_RULE);
		}
		if (!no.startsWith("FR-") || isCheckedElsewhere()) {
			return false;
		}
		Matcher codes = CODE.matcher(access);
		while (codes.find()) {
			if (!INVESTOR_CODES.contains(codes.group(1))) {
				return false;
			}
		}
		return true;
	}

	// Durumu değiştirmeyen kural: hatanın saklandığı yer orası değildir.
	public boolean isListing() {
		return title.endsWith("listeler");
	}

	// "Yetkisi olmayan rol …" kurallarını sabit senaryo her çalışmada bütün endpoint'lerde dener. Simülatör ci'da
	// kapalıdır (FR-SIM-07). Kriterinde test türü yazan kural API'den denenemez, ör. "işlem ortasında hata olursa".
	private boolean isCheckedElsewhere() {
		return access.equals("—") && related.contains(PERMISSION_RULE)
				|| area().equals("SIM") && (title + criterion).toLowerCase(Locale.of("tr")).contains("simülatör")
				|| criterion.contains("Unit test") || criterion.contains("Integration test");
	}

	@Override
	public String toString() {
		return no + " " + title;
	}
}
