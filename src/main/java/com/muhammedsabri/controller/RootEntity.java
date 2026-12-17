package com.muhammedsabri.controller;

import lombok.Getter;

/**
 * Başarılı cevapların sarmalayıcısı. JSON şekli mobil uygulamayla sözleşmedir, DEĞİŞTİRİLMEZ:
 * <pre>{ "result": true, "data": ... }</pre>
 * Hatalar buradan dönmez, GlobalExceptionHandler ApiError formatıyla döner (HTTP kodu 2xx değilse ApiError).
 */
@Getter
public class RootEntity<T> {

	// Başarıda her zaman true. Hata cevabı ApiError'dır, RootEntity değil.
	private final boolean result;

	private final T data;

	private RootEntity(T data) {
		this.result = true;
		this.data = data;
	}

	public static <T> RootEntity<T> ok(T data) {
		return new RootEntity<>(data);
	}
}
