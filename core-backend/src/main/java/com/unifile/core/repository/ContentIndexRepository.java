package com.unifile.core.repository;

import com.unifile.core.domain.entity.ContentIndex;
import com.unifile.core.domain.enums.IndexKind;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContentIndexRepository extends JpaRepository<ContentIndex, Long> {

    Optional<ContentIndex> findByFileRecordIdAndIndexKind(Long fileRecordId, IndexKind indexKind);

    void deleteByFileRecordId(Long fileRecordId);
}
