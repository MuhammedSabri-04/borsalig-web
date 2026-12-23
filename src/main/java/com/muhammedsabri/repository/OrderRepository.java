// P-4.3 – Order repository'si, P-7.4 – portföyün emirleri
package com.muhammedsabri.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

	@EntityGraph(attributePaths = "instrument")
	Page<Order> findByPortfolioId(Long portfolioId, Pageable pageable);
}
