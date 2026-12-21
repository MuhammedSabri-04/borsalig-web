// P-4.3 – Watchlist repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Watchlist;

public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {
}
