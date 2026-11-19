package com.unifile.core.repository;

import com.unifile.core.domain.entity.FileRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileRecordRepository extends JpaRepository<FileRecord, Long> {

    Optional<FileRecord> findByConnectionIdAndSourceFileId(Long connectionId, String sourceFileId);

    Page<FileRecord> findByConnectionIdAndDeletedFalse(Long connectionId, Pageable pageable);

    Page<FileRecord> findByConnectionIdAndSourceParentIdAndDeletedFalse(
        Long connectionId, String parentId, Pageable pageable);

    /**
     * Find files accessible by a user (via their connections).
     */
    @Query("""
        SELECT f FROM FileRecord f
        JOIN f.connection c
        WHERE c.user.id = :userId
          AND f.deleted = false
        """)
    Page<FileRecord> findAccessibleByUserId(@Param("userId") Long userId, Pageable pageable);

    /**
     * Keyword search on file name using LIKE (simple; full-text via native query in SearchRepository).
     */
    @Query("""
        SELECT f FROM FileRecord f
        JOIN f.connection c
        WHERE c.user.id = :userId
          AND f.deleted = false
          AND LOWER(f.name) LIKE LOWER(CONCAT('%', :query, '%'))
        """)
    Page<FileRecord> searchByName(
        @Param("userId") Long userId,
        @Param("query") String query,
        Pageable pageable
    );

    List<FileRecord> findByConnectionIdAndDeletedFalse(Long connectionId);

    long countByConnectionIdAndDeletedFalse(Long connectionId);

    /**
     * Check if a file belongs to a user (for auth check).
     */
    @Query("""
        SELECT COUNT(f) > 0 FROM FileRecord f
        JOIN f.connection c
        WHERE f.id = :fileId
          AND c.user.id = :userId
          AND f.deleted = false
        """)
    boolean isFileAccessibleByUser(@Param("fileId") Long fileId, @Param("userId") Long userId);
}
