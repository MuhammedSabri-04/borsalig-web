// P-1.3 – Hata yapısı, P-5.1 – mesajın ön eki kalktı
package com.muhammedsabri.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ErrorMessage {

	
	private MessageType messageType;
	
	// Kullanıcıya gösterilecek açıklama, tam cümle yazılır ("Bu e-posta kayıtlı"). Boşsa MessageType'ın mesajı kullanılır.
	private String ofStatic;
	
	// Mobil bu metni olduğu gibi gösterir, bu yüzden hata türünün adı başına eklenmez.
	public String prepareErrorMessage() {

		return ofStatic != null ? ofStatic : messageType.getMessage();
	}
}

