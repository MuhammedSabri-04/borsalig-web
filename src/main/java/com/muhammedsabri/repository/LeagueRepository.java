// P-4.3 – League repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.League;

public interface LeagueRepository extends JpaRepository<League, Long> {
}
