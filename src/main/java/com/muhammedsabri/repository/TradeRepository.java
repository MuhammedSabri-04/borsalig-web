// P-4.3 – Trade repository'si, P-7.2 – portföyün işlem geçmişi, P-7.4 – emirlerin işlemleri
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Trade;

public interface TradeRepository extends JpaRepository<Trade, Long> {

	@EntityGraph(attributePaths = { "order", "order.instrument" })
	Page<Trade> findByOrderPortfolioId(Long portfolioId, Pageable pageable);

	List<Trade> findByOrderIdIn(Collection<Long> orderIds);
}
