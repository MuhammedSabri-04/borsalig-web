// P-8.2 – Lig listesi süzgeci: ?scope=mine|all (FR-LGE-10, mobil B5)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.Pattern;

public record DtoLeagueQueryIU(
		@Pattern(regexp = "mine|all", message = "Kapsam mine veya all olmalı")
		String scope) {

	// Gönderilmezse kullanıcının kendi ligleri.
	public DtoLeagueQueryIU {
		scope = scope == null || scope.isBlank() ? "mine" : scope;
	}
}
