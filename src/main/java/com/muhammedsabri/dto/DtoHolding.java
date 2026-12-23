// P-7.2 – Portföydeki bir pozisyon (FR-PRT-03, FR-PRT-04)
package com.muhammedsabri.dto;

import java.math.BigDecimal;

public record DtoHolding(Long instrumentId, String symbol, String name, String marketCode, int quantity,
		int reservedQuantity, int availableQuantity, BigDecimal avgCost, BigDecimal currentPrice,
		BigDecimal marketValue, BigDecimal profitLoss, BigDecimal profitLossPercent) {
}
