package com.unifile.core.repository;

import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.enums.ProviderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProviderConnectionRepository extends JpaRepository<ProviderConnection, Long> {

    List<ProviderConnection> findByUserIdAndStatus(Long userId, ProviderStatus status);

    @EntityGraph(attributePaths = "user")
    List<ProviderConnection> findByStatus(ProviderStatus status);

    List<ProviderConnection> findByUserId(Long userId);

    Optional<ProviderConnection> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = "user")
    @Query("""
        SELECT DISTINCT c FROM ProviderConnection c
        LEFT JOIN ConnectionMember m ON m.connection.id = c.id
        WHERE c.status = :status
          AND (c.user.id = :userId OR m.user.id = :userId)
        ORDER BY c.createdAt DESC
        """)
    List<ProviderConnection> findAccessibleByUserIdAndStatus(
        @Param("userId") Long userId,
        @Param("status") ProviderStatus status
    );

    @EntityGraph(attributePaths = "user")
    @Query("""
        SELECT DISTINCT c FROM ProviderConnection c
        LEFT JOIN ConnectionMember m ON m.connection.id = c.id
        WHERE c.id = :connectionId
          AND (c.user.id = :userId OR m.user.id = :userId)
        """)
    Optional<ProviderConnection> findAccessibleByIdAndUserId(
        @Param("connectionId") Long connectionId,
        @Param("userId") Long userId
    );
}
