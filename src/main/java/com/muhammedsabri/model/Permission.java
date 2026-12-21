// P-4.2 – permissions entity'si
package com.muhammedsabri.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Yetki kodu (ORDER_CREATE gibi). Kod Spring Security'de authority olarak kullanılır, bu yüzden String.
@Entity
@Table(name = "permissions")
@Getter
@Setter
@NoArgsConstructor
public class Permission {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "code", nullable = false, unique = true, length = 50)
	private String code;

	@Column(name = "description", nullable = false, length = 200)
	private String description;
}
