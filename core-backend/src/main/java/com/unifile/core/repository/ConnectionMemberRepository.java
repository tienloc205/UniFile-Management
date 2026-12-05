package com.unifile.core.repository;

import com.unifile.core.domain.entity.ConnectionMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConnectionMemberRepository extends JpaRepository<ConnectionMember, Long> {

    @EntityGraph(attributePaths = "user")
    List<ConnectionMember> findByConnectionIdOrderByCreatedAtAsc(Long connectionId);

    Optional<ConnectionMember> findByConnectionIdAndUserId(Long connectionId, Long userId);

    Optional<ConnectionMember> findByIdAndConnectionId(Long id, Long connectionId);
}
