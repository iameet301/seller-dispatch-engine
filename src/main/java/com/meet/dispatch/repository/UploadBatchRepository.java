package com.meet.dispatch.repository;

import com.meet.dispatch.entity.UploadBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UploadBatchRepository extends JpaRepository<UploadBatch, Long> {

    boolean existsBySellerIdAndFileHash(Long sellerId, String fileHash);

    Optional<UploadBatch> findByIdAndSellerId(Long id, Long sellerId);

    Page<UploadBatch> findBySellerIdOrderByUploadedAtDesc(Long sellerId, Pageable pageable);
}