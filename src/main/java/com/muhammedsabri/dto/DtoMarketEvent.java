// P-6.3 – Piyasa olayı cevabı (FR-SIM-08)
package com.muhammedsabri.dto;

// Fiyatı güncellenen aktif varlık sayısı. Hedefte aktif varlık yoksa 0'dır, hata değildir.
public record DtoMarketEvent(int affectedInstruments) {
}
