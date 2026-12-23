// P-7.2 – Portföy detayı (FR-PRT-03, FR-PRT-05)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.util.List;

// Hesaplanmış değerlerin hepsi buradadır, istemci (mobil, React) hesap yapmaz (B11).
// cashBalance bloke nakdi de içerir; yeni emirde harcanabilecek tutar availableCash'tir.
public record DtoPortfolio(Long id, BigDecimal cashBalance, BigDecimal reservedCash, BigDecimal availableCash,
		BigDecimal holdingsValue, BigDecimal totalValue, BigDecimal startingBalance, BigDecimal profitLoss,
		List<DtoHolding> holdings) {
}
