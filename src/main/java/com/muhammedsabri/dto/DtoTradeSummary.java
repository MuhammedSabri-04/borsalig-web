// P-10.4 – Bir varlığın gün içindeki işlemleri: TradeRepository.summarize'ın satırı, cevapta yer almaz
package com.muhammedsabri.dto;

import java.math.BigDecimal;

// volume yuvarlanmamış toplamdır (fiyat × adet, komisyon hariç).
public record DtoTradeSummary(String symbol, String marketCode, long tradeCount, BigDecimal volume) {
}
