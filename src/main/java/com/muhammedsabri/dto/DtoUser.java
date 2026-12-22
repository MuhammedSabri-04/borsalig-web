// P-5.5 – Kullanıcı cevabı (FR-AUTH-05 ve FR-AUTH-12'deki user nesnesi)
package com.muhammedsabri.dto;

import java.util.List;

import com.muhammedsabri.model.Permission;
import com.muhammedsabri.model.RoleName;
import com.muhammedsabri.model.User;

// Entity cevaba konmaz, alanlar tek tek seçilir: şifre hash'i dışarı çıkamaz (NFR-SEC-01).
public record DtoUser(Long id, String email, String displayName, RoleName role, List<String> permissions) {

	// Rol ve yetkiler LAZY: kullanıcı UserRepository.findWithRole... ile okunmuş ya da transaction açık olmalı.
	public static DtoUser from(User user) {
		// Yetkiler Set'te sırasız durur. Alfabetik sıra, cevabın her istekte aynı olmasını sağlar.
		List<String> permissions = user.getRole().getPermissions().stream()
				.map(Permission::getCode)
				.sorted()
				.toList();

		return new DtoUser(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole().getName(),
				permissions);
	}
}
