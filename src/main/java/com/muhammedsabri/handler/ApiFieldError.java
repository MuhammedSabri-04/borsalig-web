// P-5.1 – Validasyon hatasının tek satırı
package com.muhammedsabri.handler;

// 400 cevabında exception.message = [{ "field": "email", "message": "..." }] (NFR-API-05).
// Mobil, mesajı field'a göre ilgili form alanının altında gösterir.
public record ApiFieldError(String field, String message) {
}
