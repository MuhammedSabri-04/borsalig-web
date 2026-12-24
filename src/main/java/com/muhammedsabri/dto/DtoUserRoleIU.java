// P-10.2 – Kullanıcının rolünü değiştirme isteği (FR-USR-04)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;

public record DtoUserRoleIU(
		// Enum değil metin: olmayan rol 400 değil 404 almalı.
		@NotBlank(message = "Rol boş olamaz")
		String role) {
}
