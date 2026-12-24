// P-4.3 – Role repository'si, P-10.2 – kilitli okuma, P-10.3 – yetkileriyle liste
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.muhammedsabri.model.Role;
import com.muhammedsabri.model.RoleName;

import jakarta.persistence.LockModeType;

public interface RoleRepository extends JpaRepository<Role, Long> {

	Optional<Role> findByName(RoleName name);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Role r where r.name = :name")
	Optional<Role> findByNameForUpdate(RoleName name);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Role r where r.id = :id")
	Optional<Role> findByIdForUpdate(Long id);

	// Yetkiler rol başına değil, aynı sorguda okunur.
	@EntityGraph(attributePaths = "permissions")
	List<Role> findAllByOrderById();
}
