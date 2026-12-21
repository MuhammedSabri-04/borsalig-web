// P-4.3 – Market repository'si
package com.muhammedsabri.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Market;

public interface MarketRepository extends JpaRepository<Market, Long> {

	Optional<Market> findByCode(String code);
}
