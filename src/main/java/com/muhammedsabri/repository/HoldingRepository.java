// P-4.3 – Holding repository'si, P-7.2 – portföylerin pozisyonları, P-7.3 – emrin pozisyonu
package com.muhammedsabri.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Holding;

public interface HoldingRepository extends JpaRepository<Holding, Long> {

	// Birden çok portföyün pozisyonları tek sorguda. EntityGraph varlık ve piyasayı da getirir,
	// yoksa her pozisyon için ayrı sorgu atılırdı.
	@EntityGraph(attributePaths = { "instrument", "instrument.market" })
	List<Holding> findByPortfolioIdInOrderByInstrumentSymbol(Collection<Long> portfolioIds);

	Optional<Holding> findByPortfolioIdAndInstrumentId(Long portfolioId, Long instrumentId);
}
