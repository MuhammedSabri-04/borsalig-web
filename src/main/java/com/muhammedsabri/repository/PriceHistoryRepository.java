// P-4.3 – PriceHistory repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.PriceHistory;

public interface PriceHistoryRepository extends JpaRepository<PriceHistory, Long> {
}
