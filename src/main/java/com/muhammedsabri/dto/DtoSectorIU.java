// P-6.2 – Sektör ekleme ve düzenleme isteği (FR-MKT-09)
package com.muhammedsabri.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DtoSectorIU(
		@NotBlank(message = "Sektör adı boş olamaz")
		@Size(max = 50, message = "Sektör adı en fazla 50 karakter olabilir")
		@Pattern(regexp = "\\P{Cntrl}*", message = "Sektör adı geçersiz karakter içeriyor")
		String name) {
}
