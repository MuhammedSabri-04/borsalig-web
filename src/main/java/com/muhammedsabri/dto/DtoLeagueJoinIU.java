// P-8.3 – Lige katılma isteği (FR-LGE-03)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// Uzunluk denetlenmez: 7 veya 9 karakterlik kod da hiçbir lige ait değildir ve 404 alır (FR-LGE-04).
public record DtoLeagueJoinIU(
		@NotBlank(message = "Davet kodu boş olamaz")
		// PostgreSQL 0 kodlu karakteri (NUL) kabul etmez, kural olmasa istek veritabanında patlardı.
		@Pattern(regexp = "\\P{Cntrl}*", message = "Davet kodu geçersiz karakter içeriyor")
		String inviteCode) {

	// Mesajdan kopyalanan kodun sonunda boşluk veya satır sonu kalabilir.
	public DtoLeagueJoinIU {
		inviteCode = inviteCode == null ? null : inviteCode.strip();
	}
}
