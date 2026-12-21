// P-4.2 – orders entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Bekleyen, gerçekleşen, reddedilen ve iptal edilen bütün emirler (K10).
@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "portfolio_id", nullable = false)
	private Portfolio portfolio;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "instrument_id", nullable = false)
	private Instrument instrument;

	@Enumerated(EnumType.STRING)
	@Column(name = "side", nullable = false, length = 20)
	private OrderSide side;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 20)
	private OrderType type = OrderType.MARKET;

	// Bekleyen satışta bloke adet budur (FR-TRD-26).
	@Column(name = "quantity", nullable = false)
	private int quantity;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private OrderStatus status;

	// Bekleyen alımda bloke tutar (FR-TRD-25). Satışta her zaman 0.
	@Column(name = "reserved_amount", nullable = false, precision = 19, scale = 2)
	private BigDecimal reservedAmount = BigDecimal.ZERO;

	// Sadece REJECTED emirde dolu; veritabanı CHECK ile zorlar.
	@Column(name = "reject_reason", length = 255)
	private String rejectReason;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	// Kullanıcının iptali ile kuyruğun işlemesi aynı emre denk gelirse biri kazanır (FR-TRD-20, 22).
	@Version
	@Column(name = "version", nullable = false)
	private Long version;
}
