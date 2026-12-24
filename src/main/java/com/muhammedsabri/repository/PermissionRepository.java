// P-4.3 – Permission repository'si, P-10.3 – sıralı liste
package com.muhammedsabri.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.Permission;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

	Optional<Permission> findByCode(String code);

	List<Permission> findAllByOrderById();
}
