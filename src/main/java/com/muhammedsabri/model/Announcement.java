// P-4.2 – announcements entity'si
package com.muhammedsabri.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "announcements")
@Getter
@Setter
@NoArgsConstructor
public class Announcement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "author_id", nullable = false)
	private User author;

	@Column(name = "title", nullable = false, length = 100)
	private String title;

	@Column(name = "body", nullable = false, length = 2000)
	private String body;

	// Düzenlemede değişmez (FR-ANN-03).
	@Column(name = "published_at", nullable = false)
	private LocalDateTime publishedAt;

	@Column(name = "updated_at")
	private LocalDateTime updatedAt;
}
