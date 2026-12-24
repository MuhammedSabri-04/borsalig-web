// P-4.3 – User repository'si, P-5.3 – rol ve yetkileriyle okuma, P-10.2 – arama ve Admin sayısı, P-10.4 – aktif kullanıcı sayısı
package com.muhammedsabri.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.RoleName;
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

	// Arama InstrumentRepository.search ile aynı kurallarla: % ve _ joker değildir, I, ı, İ ve i aynı harf sayılır.
	@EntityGraph(attributePaths = "role")
	@Query("""
			select u from User u
			where (:role is null or u.role.name = :role)
			  and (locate(lower(translate(:q, 'İIıÜÖÇŞĞ', 'iiiüöçşğ')), lower(translate(u.email, 'İIıÜÖÇŞĞ', 'iiiüöçşğ'))) > 0
			    or locate(lower(translate(:q, 'İIıÜÖÇŞĞ', 'iiiüöçşğ')), lower(translate(u.displayName, 'İIıÜÖÇŞĞ', 'iiiüöçşğ'))) > 0)""")
	Page<User> search(String q, RoleName role, Pageable pageable);

	long countByRoleNameAndActiveTrue(RoleName role);

	long countByActiveTrue();
}
