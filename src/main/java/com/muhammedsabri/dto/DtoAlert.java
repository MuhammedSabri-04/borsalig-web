// P-9.3 – Fiyat alarmı cevabı
package com.muhammedsabri.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.muhammedsabri.model.AlertCondition;
import com.muhammedsabri.model.Instrument;
import com.muhammedsabri.model.PriceAlert;

// triggeredAt: alarm tetiklenmediyse null.
public record DtoAlert(Long id, Long instrumentId, String symbol, String name, AlertCondition condition,
		BigDecimal targetPrice, boolean active, LocalDateTime createdAt, LocalDateTime triggeredAt) {

	public static DtoAlert from(PriceAlert alert) {
		Instrument instrument = alert.getInstrument();
		return new DtoAlert(alert.getId(), instrument.getId(), instrument.getSymbol(), instrument.getName(),
				alert.getCondition(), alert.getTargetPrice(), alert.isActive(), alert.getCreatedAt(),
				alert.getTriggeredAt());
	}
}
