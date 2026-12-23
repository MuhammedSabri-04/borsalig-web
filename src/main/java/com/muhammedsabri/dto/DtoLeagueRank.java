// P-8.4 – Lig sıralamasının bir satırı (FR-LGE-12)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Portföy id'si bilerek yok: sıralamayı üye olmayan da görür (INV-07).
// profitLoss = totalValue − ligin başlangıç bakiyesi.
public record DtoLeagueRank(int rank, Long userId, String displayName, BigDecimal totalValue, BigDecimal profitLoss,
		LocalDateTime joinedAt) {
}
