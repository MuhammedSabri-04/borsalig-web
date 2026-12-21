// P-4.3 – Portfolio repository'si
package com.muhammedsabri.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Portfolio;

public interface PortfolioRepository extends JpaRepository<Portfolio, Long> {

	// Kişisel portföy: league boş (FR-PRT-01).
	Optional<Portfolio> findByUserIdAndLeagueIsNull(Long userId);
}
