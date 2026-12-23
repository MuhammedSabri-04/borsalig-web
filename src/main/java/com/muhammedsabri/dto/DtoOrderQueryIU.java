// P-7.4 – Emir listesi isteği: ?portfolioId= (FR-TRD-18)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotNull;

public record DtoOrderQueryIU(
		@NotNull(message = "Portföy boş olamaz")
		Long portfolioId) {
}
