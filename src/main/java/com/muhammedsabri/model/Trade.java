// P-4.2 – trades entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Sadece FILLED emir işlem kaydı üretir; bir emre bir işlem (FR-TRD-02, FR-PRT-07).
@Entity
@Table(name = "trades")
@Getter
@Setter
@NoArgsConstructor
public class Trade {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false, unique = true)
	private Order order;

	@Column(name = "price", nullable = false, precision = 19, scale = 4)
	private BigDecimal price;

	@Column(name = "quantity", nullable = false)
	private int quantity;

	@Column(name = "commission", nullable = false, precision = 19, scale = 2)
	private BigDecimal commission;

	@Column(name = "executed_at", nullable = false)
	private LocalDateTime executedAt;
}
