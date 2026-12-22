// P-4.3 – Market repository'si, P-6.2 – listeleme ve kod benzersizliği
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Market;

public interface MarketRepository extends JpaRepository<Market, Long> {

	Optional<Market> findByCode(String code);

	List<Market> findAllByOrderById();

	List<Market> findByActiveTrueOrderById();

	boolean existsByCode(String code);

	// Düzenlemede: kod başka bir piyasada var mı? Piyasanın kendi kodu çakışma sayılmaz.
	boolean existsByCodeAndIdNot(String code, Long id);
}
