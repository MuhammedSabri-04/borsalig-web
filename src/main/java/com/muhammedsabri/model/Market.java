// P-4.2 – markets entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;
import java.time.LocalTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Saatler İstanbul saatidir. open_time = close_time ise gün boyu açık (FR-SIM-01).
@Entity
@Table(name = "markets")
@Getter
@Setter
@NoArgsConstructor
public class Market {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "code", nullable = false, unique = true, length = 10)
	private String code;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	// Sadece bilgi, kur dönüşümü yok (S10).
	@Column(name = "currency", nullable = false, length = 3)
	private String currency;

	@Column(name = "open_time", nullable = false)
	private LocalTime openTime;

	@Column(name = "close_time", nullable = false)
	private LocalTime closeTime;

	@Column(name = "commission_rate", nullable = false, precision = 5, scale = 4)
	private BigDecimal commissionRate;

	@Column(name = "weekend_open", nullable = false)
	private boolean weekendOpen = false;

	@Column(name = "active", nullable = false)
	private boolean active = true;
}
