// P-4.2 – portfolios entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// league boşsa kişisel portföy (FR-PRT-01). Kullanıcı başına tek kişisel portföyü V1'deki kısmi unique index sağlar.
@Entity
@Table(name = "portfolios")
@Getter
@Setter
@NoArgsConstructor
public class Portfolio {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "league_id")
	private League league;

	// Bloke dahil nakit (INV-01, FR-PRT-03).
	@Column(name = "cash_balance", nullable = false, precision = 19, scale = 2)
	private BigDecimal cashBalance;

	// Bekleyen alımların blokajı (FR-TRD-25).
	@Column(name = "reserved_cash", nullable = false, precision = 19, scale = 2)
	private BigDecimal reservedCash = BigDecimal.ZERO;

	@Column(name = "starting_balance", nullable = false, precision = 19, scale = 2)
	private BigDecimal startingBalance;

	// Optimistic locking: aynı portföye eşzamanlı iki değişiklikten ikincisi hata alır (FR-TRD-19).
	@Version
	@Column(name = "version", nullable = false)
	private Long version;
}
