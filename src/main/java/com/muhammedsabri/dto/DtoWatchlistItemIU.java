// P-9.1 – İzleme listesine varlık ekleme isteği (FR-WCH-05)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotNull;

public record DtoWatchlistItemIU(
		@NotNull(message = "Varlık boş olamaz")
		Long instrumentId) {
}
