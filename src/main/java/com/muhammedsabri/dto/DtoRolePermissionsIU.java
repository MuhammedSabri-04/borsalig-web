// P-10.3 – Rolün yeni yetki listesi (FR-ROLE-03)
package com.muhammedsabri.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

// Tam listedir, listede olmayan kod rolden çıkar. Boş liste geçerlidir (rolün hiç yetkisi kalmaz), eksik alan değildir.
public record DtoRolePermissionsIU(
		@NotNull(message = "Yetki listesi gönderilmeli")
		List<@NotNull(message = "Yetki kodu boş olamaz") String> permissions) {
}
