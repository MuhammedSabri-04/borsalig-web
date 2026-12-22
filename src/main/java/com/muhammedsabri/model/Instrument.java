// P-4.2 – instruments entity'si, P-6.3 – sadece değişen kolonu yazma
package com.muhammedsabri.model;

import java.math.BigDecimal;

import org.hibernate.annotations.DynamicUpdate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Hibernate normalde UPDATE'e bütün kolonları yazar: fiyat adımı, o sırada yöneticinin pasifleştirdiği varlığı
// yeniden aktif yapardı. @DynamicUpdate ile sadece değişen kolon yazılır.
@Entity
@DynamicUpdate
@Table(name = "instruments")
@Getter
@Setter
@NoArgsConstructor
public class Instrument {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "market_id", nullable = false)
	private Market market;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "sector_id", nullable = false)
	private Sector sector;

	// Büyük harfe çevrilerek saklanır; veritabanı CHECK ile zorlar (FR-MKT-10).
	@Column(name = "symbol", nullable = false, unique = true, length = 20)
	private String symbol;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	@Column(name = "current_price", nullable = false, precision = 19, scale = 4)
	private BigDecimal currentPrice;

	@Column(name = "active", nullable = false)
	private boolean active = true;
}
