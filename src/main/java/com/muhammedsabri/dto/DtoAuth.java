// P-5.5 – Kayıt ve giriş cevabı (FR-AUTH-05)
package com.muhammedsabri.dto;

import java.time.LocalDateTime;

// expiresAt İstanbul saatiyle, "2026-12-22T10:00:00" biçiminde gider (NFR-API-08).
public record DtoAuth(String token, LocalDateTime expiresAt, DtoUser user) {
}
