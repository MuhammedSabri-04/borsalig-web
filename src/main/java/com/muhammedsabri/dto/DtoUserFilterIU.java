// P-10.2 – Kullanıcı arama süzgeci: ?q=&role= (FR-USR-01)
package com.muhammedsabri.dto;

import com.muhammedsabri.model.RoleName;

import jakarta.validation.constraints.Pattern;

// İkisi de isteğe bağlıdır. role gönderilmezse null kalır ve süzmez, bilinmeyen rol 400 alır.
public record DtoUserFilterIU(
		@Pattern(regexp = "\\P{Cntrl}*", message = "Arama metni geçersiz karakter içeriyor")
		String q,

		RoleName role) {

	// Boş metin her kullanıcıda bulunur, yani o da süzmez.
	public DtoUserFilterIU {
		q = q == null ? "" : q.strip();
	}
}
