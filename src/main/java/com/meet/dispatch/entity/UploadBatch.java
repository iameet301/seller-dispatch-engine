package com.meet.dispatch.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import jakarta.persistence.Basic;
import jakarta.persistence.FetchType;
import jakarta.persistence.Lob;
@Entity
@Table(
    name = "upload_batches",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_seller_file_hash", columnNames = {"seller_id", "file_hash"})
    }
)
public class UploadBatch {

    public enum Marketplace {
        MEESHO,
        FLIPKART
    }

    public enum BatchStatus {
        PROCESSING,
        COMPLETED,
        PARTIAL_FAILURE,
        FAILED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seller_id", nullable = false)
    private Seller seller;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "file_hash", nullable = false, length = 64)
    private String fileHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "marketplace", nullable = false, length = 20)
    private Marketplace marketplace;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private BatchStatus status = BatchStatus.PROCESSING;

    @Column(name = "total_pages", nullable = false)
    private Integer totalPages = 0;

    @Column(name = "total_orders_parsed", nullable = false)
    private Integer totalOrdersParsed = 0;

    @Column(name = "total_units_deducted", nullable = false)
    private Integer totalUnitsDeducted = 0;

    @Column(name = "error_summary", length = 1000)
    private String errorSummary;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    public UploadBatch() {
    }

    @PrePersist
    protected void onCreate() {
        if (this.uploadedAt == null) {
            this.uploadedAt = LocalDateTime.now();
        }
    }
    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "pdf_data", columnDefinition = "LONGBLOB")
    private byte[] pdfData;

    public byte[] getPdfData() {
        return pdfData;
    }

    public void setPdfData(byte[] pdfData) {
        this.pdfData = pdfData;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Seller getSeller() {
        return seller;
    }

    public void setSeller(Seller seller) {
        this.seller = seller;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getFileHash() {
        return fileHash;
    }

    public void setFileHash(String fileHash) {
        this.fileHash = fileHash;
    }

    public Marketplace getMarketplace() {
        return marketplace;
    }

    public void setMarketplace(Marketplace marketplace) {
        this.marketplace = marketplace;
    }

    public BatchStatus getStatus() {
        return status;
    }

    public void setStatus(BatchStatus status) {
        this.status = status;
    }

    public Integer getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(Integer totalPages) {
        this.totalPages = totalPages;
    }

    public Integer getTotalOrdersParsed() {
        return totalOrdersParsed;
    }

    public void setTotalOrdersParsed(Integer totalOrdersParsed) {
        this.totalOrdersParsed = totalOrdersParsed;
    }

    public Integer getTotalUnitsDeducted() {
        return totalUnitsDeducted;
    }

    public void setTotalUnitsDeducted(Integer totalUnitsDeducted) {
        this.totalUnitsDeducted = totalUnitsDeducted;
    }

    public String getErrorSummary() {
        return errorSummary;
    }

    public void setErrorSummary(String errorSummary) {
        this.errorSummary = errorSummary;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
}