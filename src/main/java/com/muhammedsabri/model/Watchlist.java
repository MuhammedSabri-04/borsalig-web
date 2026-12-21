// P-4.2 – watchlists entity'si
package com.muhammedsabri.model;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "watchlists",
		uniqueConstraints = @UniqueConstraint(name = "uk_watchlists_user_name", columnNames = { "user_id", "name" }))
@Getter
@Setter
@NoArgsConstructor
public class Watchlist {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "name", nullable = false, length = 50)
	private String name;

	// watchlist_items: aynı varlık bir listede bir kez (FR-WCH-05, birleşik PK).
	@ManyToMany
	@JoinTable(name = "watchlist_items",
			joinColumns = @JoinColumn(name = "watchlist_id"),
			inverseJoinColumns = @JoinColumn(name = "instrument_id"))
	private Set<Instrument> instruments = new HashSet<>();
}
