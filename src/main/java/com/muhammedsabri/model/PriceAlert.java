// P-4.2 – price_alerts entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Sadece tetiklenince pasifleşir: active = (triggeredAt == null), veritabanı CHECK ile zorlar (FR-ALR-03).
@Entity
@Table(name = "price_alerts")
@Getter
@Setter
@NoArgsConstructor
public class PriceAlert {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "instrument_id", nullable = false)
	private Instrument instrument;

	@Enumerated(EnumType.STRING)
	@Column(name = "condition", nullable = false, length = 20)
	private AlertCondition condition;

	@Column(name = "target_price", nullable = false, precision = 19, scale = 4)
	private BigDecimal targetPrice;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "triggered_at")
	private LocalDateTime triggeredAt;
}
