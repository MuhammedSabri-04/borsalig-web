// P-4.2 – users entity'si, P-5.3 – Spring Security kullanıcısı (UserDetails), P-6.1 – hasPermission, P-10.2 – sadece değişen kolonu yazma
package com.muhammedsabri.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.hibernate.annotations.DynamicUpdate;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Hibernate normalde UPDATE'e bütün kolonları yazar: kullanıcı adını değiştirirken Admin onu pasifleştirirse hesap
// eski değerlerle yeniden aktif olurdu. @DynamicUpdate ile sadece değişen kolon yazılır (Instrument'taki gibi).
@Entity
@DynamicUpdate
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User implements UserDetails {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Küçük harfe çevrilerek saklanır; veritabanı CHECK ile zorlar (FR-AUTH-03).
	@Column(name = "email", nullable = false, unique = true, length = 254)
	private String email;

	// BCrypt hash. Hiçbir cevapta yer almaz (NFR-SEC-01).
	@Column(name = "password_hash", nullable = false, length = 100)
	private String passwordHash;

	@Column(name = "display_name", nullable = false, length = 50)
	private String displayName;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "role_id", nullable = false)
	private Role role;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	// E-posta her yerde bununla küçültülür. Locale.ROOT şart: Türkçe sistemde varsayılan locale "I" harfini "ı" yapar,
	// kullanıcı ALI@X.COM ile kayıt olup ali@x.com ile giremezdi.
	public static String normalizeEmail(String email) {
		return email.toLowerCase(Locale.ROOT);
	}

	// Hem rol (ROLE_INVESTOR) hem rolün yetki kodları (ORDER_CREATE ...). @PreAuthorize yetki koduna bakar (NFR-SEC-08).
	// role ve permissions LAZY: kullanıcı UserRepository.findWithRole... ile okunmuş olmalı.
	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		List<GrantedAuthority> authorities = new ArrayList<>();
		authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getName().name()));
		for (Permission permission : role.getPermissions()) {
			authorities.add(new SimpleGrantedAuthority(permission.getCode()));
		}
		return authorities;
	}

	// Cevabı yetkiye göre değişen listeler için (pasif piyasaları kim görür). Erişimi kapatmak @PreAuthorize'ın işidir.
	// Rol adına bakmaz: Admin bir yetkiyi başka role verince liste de ona göre değişir (NFR-SEC-08).
	public boolean hasPermission(String code) {
		return role.getPermissions().stream().anyMatch(permission -> permission.getCode().equals(code));
	}

	@Override
	public String getPassword() {
		return passwordHash;
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public boolean isEnabled() {
		return active;
	}
}
