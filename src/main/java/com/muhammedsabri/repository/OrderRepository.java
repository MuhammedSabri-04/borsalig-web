// P-4.3 – Order repository'si, P-7.4 – portföyün emirleri, P-7.5 – bekleyen emirler
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

	@EntityGraph(attributePaths = "instrument")
	Page<Order> findByPortfolioId(Long portfolioId, Pageable pageable);

	// Sadece id'ler: her emir kendi transaction'ında yeniden okunur (FR-TRD-20). Sıra verilme sırasıdır.
	@Query("""
			select o.id from Order o
			where o.status = PENDING and o.instrument.market.id in :marketIds
			order by o.createdAt, o.id""")
	List<Long> findPendingIds(Collection<Long> marketIds);
}
