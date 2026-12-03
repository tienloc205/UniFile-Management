package com.unifile.core.repository;

import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.enums.ProviderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
