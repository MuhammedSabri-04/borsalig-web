// P-4.3 – Trade repository'si, P-7.2 – portföyün işlem geçmişi, P-7.4 – emirlerin işlemleri, P-10.4 – günlük özet
package com.muhammedsabri.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.dto.DtoTradeSummary;
import com.muhammedsabri.model.Trade;

public interface TradeRepository extends JpaRepository<Trade, Long> {

	@EntityGraph(attributePaths = { "order", "order.instrument" })
	Page<Trade> findByOrderPortfolioId(Long portfolioId, Pageable pageable);

	List<Trade> findByOrderIdIn(Collection<Long> orderIds);

	// from dahil, to hariç. İşlem kaydı sadece FILLED emirde vardır, emrin durumuna bakmak gerekmez (FR-RPT-03).
	@Query("""
			select new com.muhammedsabri.dto.DtoTradeSummary(i.symbol, m.code, count(t), sum(t.price * t.quantity))
			from Trade t join t.order o join o.instrument i join i.market m
			where t.executedAt >= :from and t.executedAt < :to
			group by i.symbol, m.code""")
	List<DtoTradeSummary> summarize(LocalDateTime from, LocalDateTime to);
}
