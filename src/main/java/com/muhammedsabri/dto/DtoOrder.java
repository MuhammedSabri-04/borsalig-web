// P-7.3 – Emir cevabı (FR-TRD-18)
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.Order;
import com.muhammedsabri.model.OrderSide;
import com.muhammedsabri.model.OrderStatus;
import com.muhammedsabri.model.OrderType;
import com.muhammedsabri.model.Trade;

// Alanlar duruma göre dolar, diğerleri null'dır:
// FILLED → price, commission, executedAt · REJECTED → rejectReason · PENDING → alımda reservedAmount, satışta reservedQuantity.
public record DtoOrder(Long id, Long portfolioId, Long instrumentId, String symbol, OrderSide side, OrderType type,
		int quantity, OrderStatus status, LocalDateTime createdAt, BigDecimal price, BigDecimal commission,
		LocalDateTime executedAt, String rejectReason, BigDecimal reservedAmount, Integer reservedQuantity) {

	// trade sadece gerçekleşen emirde vardır, diğerlerinde null verilir.
	public static DtoOrder from(Order order, Trade trade) {
		Instrument instrument = order.getInstrument();
		// Kayıttaki bloke tutar emir sonuçlanınca da durur (FR-TRD-27), ama artık para bloke değildir: gösterilmez.
		boolean pending = order.getStatus() == OrderStatus.PENDING;
		boolean buy = order.getSide() == OrderSide.BUY;
		return new DtoOrder(order.getId(), order.getPortfolio().getId(), instrument.getId(), instrument.getSymbol(),
				order.getSide(), order.getType(), order.getQuantity(), order.getStatus(), order.getCreatedAt(),
				trade == null ? null : trade.getPrice(), trade == null ? null : trade.getCommission(),
				trade == null ? null : trade.getExecutedAt(), order.getRejectReason(),
				pending && buy ? order.getReservedAmount() : null, pending && !buy ? order.getQuantity() : null);
	}
}
