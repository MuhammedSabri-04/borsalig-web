// P-6.4 – Varlık arama süzgeci: ?market=&sector=&q=&includeInactive= (FR-MKT-03)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.Pattern;

// Hepsi isteğe bağlıdır. market piyasa kodu (BIST), sector sektör id'sidir.
public record DtoInstrumentFilterIU(
		// Kontrol karakteri yasağı: PostgreSQL metin içinde NUL kabul etmez, kural olmasa istek 500 dönerdi.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Piyasa kodu geçersiz karakter içeriyor")
		String market,

		Long sector,

		@Pattern(regexp = "\\P{Cntrl}*", message = "Arama metni geçersiz karakter içeriyor")
		String q,

		Boolean includeInactive) {

	// null market "süzme" demektir. Boş q her varlıkta bulunur, yani o da süzmez.
	public DtoInstrumentFilterIU {
		market = market == null || market.isBlank() ? null : market;
		q = q == null ? "" : q.strip();
		includeInactive = includeInactive != null && includeInactive;
	}
}
