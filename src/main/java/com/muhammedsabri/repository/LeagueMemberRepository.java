// P-4.3 – LeagueMember repository'si
package com.muhammedsabri.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.muhammedsabri.model.LeagueMember;

public interface LeagueMemberRepository extends JpaRepository<LeagueMember, Long> {
}
