// P-4.2 – holdings entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Adedi 0'a inen pozisyon silinir (FR-TRD-06); veritabanı quantity >= 1 ister.
@Entity
@Table(name = "holdings",
		uniqueConstraints = @UniqueConstraint(name = "uk_holdings_portfolio_instrument", columnNames = { "portfolio_id", "instrument_id" }))
@Getter
@Setter
@NoArgsConstructor
public class Holding {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "portfolio_id", nullable = false)
	private Portfolio portfolio;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "instrument_id", nullable = false)
	private Instrument instrument;

	@Column(name = "quantity", nullable = false)
	private int quantity;

	// Bekleyen satışların blokajı (FR-TRD-26).
	@Column(name = "reserved_quantity", nullable = false)
	private int reservedQuantity = 0;

	// Fiyat gibi 4 hane; komisyon katılmaz (FR-TRD-04).
	@Column(name = "avg_cost", nullable = false, precision = 19, scale = 4)
	private BigDecimal avgCost;

	@Version
	@Column(name = "version", nullable = false)
	private Long version;
}
