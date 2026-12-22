// P-4.3 – PriceHistory repository'si, P-6.4 – son kayıtlar
package com.muhammedsabri.repository;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.PriceHistory;

public interface PriceHistoryRepository extends JpaRepository<PriceHistory, Long> {

	// Yeniden eskiye. Aynı saniyede yazılan kayıtların sırasını id belirler.
	List<PriceHistory> findByInstrumentIdOrderByRecordedAtDescIdDesc(Long instrumentId, Limit limit);
}
