// P-4.2 – leagues entity'si, P-7.1 – durumun saatten hesaplanması
package com.muhammedsabri.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "leagues")
@Getter
@Setter
@NoArgsConstructor
public class League {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "name", nullable = false, length = 50)
	private String name;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "owner_id", nullable = false)
	private User owner;

	// Oluşturulduktan sonra değişmez (FR-LGE-07, INV-04).
	@Column(name = "starting_balance", nullable = false, precision = 19, scale = 2)
	private BigDecimal startingBalance;

	@Column(name = "start_at", nullable = false)
	private LocalDateTime startAt;

	@Column(name = "end_at", nullable = false)
	private LocalDateTime endAt;

	// Sadece bitişin işlenip işlenmediğini tutar. API'deki durum saatten hesaplanır (FR-LGE-25).
	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 20)
	private LeagueStatus status = LeagueStatus.PENDING;

	@Column(name = "invite_code", nullable = false, unique = true, length = 8)
	private String inviteCode;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "winner_id")
	private User winner;

	// Ligde işlem yapılabilecek piyasalar (FR-LGE-02, FR-TRD-15).
	@ManyToMany
	@JoinTable(name = "league_markets",
			joinColumns = @JoinColumn(name = "league_id"),
			inverseJoinColumns = @JoinColumn(name = "market_id"))
	private Set<Market> markets = new HashSet<>();

	// API'de gösterilen ve emirde bakılan durum budur, kayıtlı status değil (FR-LGE-25, FR-LGE-18).
	// Bitiş görevi birkaç saniye geç çalışsa da lig endAt anında bitmiş sayılır.
	public LeagueStatus statusAt(LocalDateTime now) {
		// Zamanından önce bitirilen lig: endAt gelmemiş olsa da bitmiştir (FR-LGE-19).
		if (status == LeagueStatus.FINISHED || !now.isBefore(endAt)) {
			return LeagueStatus.FINISHED;
		}
		return now.isBefore(startAt) ? LeagueStatus.PENDING : LeagueStatus.ACTIVE;
	}
}
