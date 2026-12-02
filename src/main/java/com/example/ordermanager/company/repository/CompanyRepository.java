package com.example.ordermanager.company.repository;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.entity.CompanyApprovalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from Company c where c.id = :id")
  Optional<Company> findByIdForUpdate(@Param("id") Long id);

  Optional<Company> findByName(String name);

  List<Company> findByApprovalStatusOrderByCreatedAtDesc(CompanyApprovalStatus approvalStatus);

  long countByApprovalStatus(CompanyApprovalStatus approvalStatus);

  long countByActive(boolean active);

  /** Loads logo and signature bytes only for an explicit asset-display or snapshot request. */
  @Query(value = "select logo_data as \"logoData\", logo_content_type as \"logoContentType\", "
      + "signature_data as \"signatureData\", signature_content_type as \"signatureContentType\" "
      + "from companies where id = :companyId", nativeQuery = true)
  Optional<CompanyAssetProjection> findAssetsByCompanyId(@Param("companyId") Long companyId);

  /** Persists an uploaded company logo without loading or changing the signature asset. */
  @Modifying
  @Transactional
  @Query(value = "update companies set logo_data = :logoData, logo_content_type = :contentType "
      + "where id = :companyId", nativeQuery = true)
  int updateLogoAsset(@Param("companyId") Long companyId, @Param("logoData") byte[] logoData,
      @Param("contentType") String contentType);

  /** Persists an uploaded company signature without loading or changing the logo asset. */
  @Modifying
  @Transactional
  @Query(value = "update companies set signature_data = :signatureData, "
      + "signature_content_type = :contentType where id = :companyId", nativeQuery = true)
  int updateSignatureAsset(@Param("companyId") Long companyId,
      @Param("signatureData") byte[] signatureData, @Param("contentType") String contentType);

  /** Read-only projection returned by the explicit company asset query. */
  interface CompanyAssetProjection {
    byte[] getLogoData();

    String getLogoContentType();

    byte[] getSignatureData();

    String getSignatureContentType();
  }
}

