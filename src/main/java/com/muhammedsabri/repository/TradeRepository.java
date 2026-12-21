// P-4.3 – Trade repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Trade;

public interface TradeRepository extends JpaRepository<Trade, Long> {
}
