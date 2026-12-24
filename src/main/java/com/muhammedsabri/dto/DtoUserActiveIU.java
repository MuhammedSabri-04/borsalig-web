// P-10.2 – Kullanıcıyı pasifleştirme ve yeniden aktifleştirme isteği (FR-USR-05)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotNull;

// Boolean (boolean değil): alan gönderilmezse sessizce false sayılıp hesap kapanmasın, 400 dönsün.
public record DtoUserActiveIU(
		@NotNull(message = "Aktiflik boş olamaz")
		Boolean active) {
}
