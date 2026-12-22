// P-1.3 – Hata yapısı, P-5.1 – createTime İstanbul saatiyle
package com.muhammedsabri.handler;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Exception<E> {

	private String hostName;

	private String path;

	// "2026-12-21T10:00:00", İstanbul saati (NFR-API-08).
	private LocalDateTime createTime;

	// MessageType kodu ("1001" gibi). Mesaj Türkçe metin olduğu için testler ve AI ajanı hatayı bununla ayırt eder.
	private String code;

	private  E  message;
}
