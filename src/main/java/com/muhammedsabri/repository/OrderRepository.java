// P-4.3 – Order repository'si, P-7.4 – portföyün emirleri, P-7.5 – bekleyen emirler, P-8.1 – emrin ligi, P-10.2 – kullanıcının emri var mı, P-11.7 – durum süzgeci
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Order;
import com.muhammedsabri.model.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

	// status null ise bütün durumlar gelir (FR-TRD-18).
	@EntityGraph(attributePaths = "instrument")
	@Query("select o from Order o where o.portfolio.id = :portfolioId and (:status is null or o.status = :status)")
	Page<Order> search(Long portfolioId, OrderStatus status, Pageable pageable);

	// Sadece id'ler: her emir kendi transaction'ında yeniden okunur (FR-TRD-20). Sıra verilme sırasıdır.
	@Query("""
			select o.id from Order o
			where o.status = PENDING and o.instrument.market.id in :marketIds
			order by o.createdAt, o.id""")
	List<Long> findPendingIds(Collection<Long> marketIds);

	// Emir okunmadan önce kilitlenecek lig (P-8.1). Kişisel portföyün emrinde boş.
	@Query("select o.portfolio.league.id from Order o where o.id = :orderId")
	Optional<Long> findLeagueId(Long orderId);

	// Emrin durumu fark etmez: reddedilmiş ve iptal edilmiş emir de geçmiştir (FR-USR-07).
	boolean existsByPortfolioUserId(Long userId);

	List<Order> findByPortfolioIdInAndStatus(Collection<Long> portfolioIds, OrderStatus status);
}
