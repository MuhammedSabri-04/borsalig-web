// P-13.1 – Ajanın işini yapamadığı durumlar (çıkış kodu 2)
package com.muhammedsabri.agent;

// Uygulamada bulunan bir hata DEĞİLDİR: uygulama kapalı, ayar eksik, anahtar geçersiz gibi durumlar.
// Mesaj pipeline logunda görünür, içine şifre veya token yazılmaz.
public class AgentException extends RuntimeException {

	public AgentException(String message) {
		super(message);
	}

	public AgentException(String message, Throwable cause) {
		super(message, cause);
	}
}
