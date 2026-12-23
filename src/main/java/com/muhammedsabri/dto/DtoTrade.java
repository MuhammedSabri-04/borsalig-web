// P-7.2 – İşlem geçmişindeki bir kayıt (FR-PRT-07)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.muhammedsabri.model.Order;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.Trade;

public record DtoTrade(Long id, Long orderId, Long instrumentId, String symbol, OrderSide side, int quantity,
		BigDecimal price, BigDecimal commission, LocalDateTime executedAt) {

	// Emir ve varlık LAZY'dir: bu metot transaction içinde, yani serviste çağrılır.
	public static DtoTrade from(Trade trade) {
		Order order = trade.getOrder();
		return new DtoTrade(trade.getId(), order.getId(), order.getInstrument().getId(),
				order.getInstrument().getSymbol(), order.getSide(), trade.getQuantity(), trade.getPrice(),
				trade.getCommission(), trade.getExecutedAt());
	}
}
