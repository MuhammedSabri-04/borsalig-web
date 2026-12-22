// P-4.3 – User repository'si, P-5.3 – rol ve yetkileriyle okuma
package com.muhammedsabri.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.User;

public interface UserRepository extends JpaRepository<User, Long> {

	boolean existsByEmail(String email);

	Optional<User> findByEmail(String email);

	// Kullanıcı, rolü ve rolün yetkileri tek sorguda gelir. JWT filtresi transaction dışında çalıştığı için
	// düz findById ile getAuthorities() LazyInitializationException verirdi (open-in-view=false).
	@EntityGraph(attributePaths = { "role", "role.permissions" })
	Optional<User> findWithRoleById(Long id);

	@EntityGraph(attributePaths = { "role", "role.permissions" })
	Optional<User> findWithRoleByEmail(String email);
}
