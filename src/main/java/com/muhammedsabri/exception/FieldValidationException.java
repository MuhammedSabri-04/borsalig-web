// P-6.1 – Serviste bulunan alan hatası
package com.muhammedsabri.exception;

import lombok.Getter;

// Anotasyonla yazılamayan alan kuralları için (kapanış saati açılıştan önce, yüzde 0). Cevabı @Valid hatasıyla
// aynıdır: 400 ve [{field, message}]. BaseException kullanılsaydı alan adı kaybolur, form hatayı yerinde gösteremezdi.
@Getter
public class FieldValidationException extends RuntimeException {

	private final String field;

	public FieldValidationException(String field, String message) {
		super(message);
		this.field = field;
	}
}
