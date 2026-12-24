// P-4.3 – Watchlist repository'si, P-9.1 – kullanıcının listeleri, ad benzersizliği ve kilitli okuma
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Watchlist;

import jakarta.persistence.LockModeType;

public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {

	// EntityGraph varlıkları aynı sorguda getirir, yoksa her liste için ayrı sorgu atılırdı.
	@EntityGraph(attributePaths = "instruments")
	List<Watchlist> findByUserIdOrderById(Long userId);

	// Listeyi değiştiren her işlem satırı kilitler: aynı varlığı aynı anda ekleyen iki istekten ikincisi birinciyi
	// bekler, varlığı listede görür ve 409 alır. Kilit olmasa ikisi de ekler, ikincisi 500 alırdı.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select w from Watchlist w where w.id = :id")
	Optional<Watchlist> findByIdForUpdate(Long id);

	boolean existsByUserIdAndName(Long userId, String name);

	// Ad değiştirirken: listenin kendi adı çakışma sayılmaz.
	boolean existsByUserIdAndNameAndIdNot(Long userId, String name, Long id);
}
