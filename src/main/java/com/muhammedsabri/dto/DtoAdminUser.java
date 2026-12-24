// P-10.2 – Yönetim ekranındaki kullanıcı (FR-USR-01)
package com.muhammedsabri.dto;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;

// DtoUser giriş cevabıdır, bu yüzden ayrı: orada yetki listesi, burada hesabın durumu var. Şifre ikisinde de yok.
public record DtoAdminUser(Long id, String email, String displayName, RoleName role, boolean active,
		LocalDateTime createdAt) {

	public static DtoAdminUser from(User user) {
		return new DtoAdminUser(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole().getName(),
				user.isActive(), user.getCreatedAt().truncatedTo(ChronoUnit.SECONDS));
	}
}
