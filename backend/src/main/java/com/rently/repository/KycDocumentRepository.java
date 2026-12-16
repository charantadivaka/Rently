package com.rently.repository;

import com.rently.model.KycDocument;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface KycDocumentRepository extends JpaRepository<KycDocument, Long> {
    @EntityGraph(attributePaths = {"user"})
    List<KycDocument> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<KycDocument> findByStatusOrderByCreatedAtDesc(String status);

    boolean existsByUserIdAndDocTypeAndStatusIn(Long userId, String docType, List<String> statuses);

    long countByStatus(String status);
}
