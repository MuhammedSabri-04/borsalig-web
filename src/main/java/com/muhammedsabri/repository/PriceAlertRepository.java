// P-4.3 – PriceAlert repository'si, P-9.3 – kullanıcının alarmları
package com.muhammedsabri.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.PriceAlert;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {

	// Varlıklar alarm başına değil, aynı sorguda okunur.
	@EntityGraph(attributePaths = "instrument")
	Page<PriceAlert> findByUserId(Long userId, Pageable pageable);
}
