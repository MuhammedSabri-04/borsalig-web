// P-4.2 – league_members entity'si
package com.muhammedsabri.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "league_members",
		uniqueConstraints = @UniqueConstraint(name = "uk_league_members_league_user", columnNames = { "league_id", "user_id" }))
@Getter
@Setter
@NoArgsConstructor
public class LeagueMember {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "league_id", nullable = false)
	private League league;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, length = 20)
	private LeagueMemberRole role;

	// Sıralamada eşitlik bozucu (FR-LGE-12).
	@Column(name = "joined_at", nullable = false)
	private LocalDateTime joinedAt;

	// Bitişteki toplam varlık; biten ligin sıralaması bununla (FR-LGE-16).
	@Column(name = "final_value", precision = 19, scale = 2)
	private BigDecimal finalValue;

	// Süren ligden ayrıldıysa dolu (FR-LGE-23).
	@Column(name = "left_at")
	private LocalDateTime leftAt;
}
