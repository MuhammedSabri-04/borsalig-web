// P-7.4 – Emir listesi isteği: ?portfolioId= (FR-TRD-18), P-11.7 – isteğe bağlı ?status=
package com.muhammedsabri.dto;

import com.muhammedsabri.model.OrderStatus;

import jakarta.validation.constraints.NotNull;

// status gönderilmezse null kalır ve süzmez, bilinmeyen durum 400 alır.
public record DtoOrderQueryIU(
		@NotNull(message = "Portföy boş olamaz")
		Long portfolioId,

		OrderStatus status) {
}
