package com.example.ordermanager.company.service;

import com.example.ordermanager.company.entity.Company;
import com.example.ordermanager.company.entity.CompanyApprovalStatus;
import com.example.ordermanager.company.entity.CompanyAddress;
import com.example.ordermanager.company.repository.CompanyAddressRepository;
import com.example.ordermanager.company.repository.CompanyRepository;
import com.example.ordermanager.user.entity.User;
import com.example.ordermanager.user.service.EmailService;
import com.example.ordermanager.user.service.UserService;
import com.example.ordermanager.utils.PhoneNumberUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Service for managing companies (tenants) in the multi-tenant system.
 */
@Service
public class CompanyService {

  private static final Logger log = LoggerFactory.getLogger(CompanyService.class);

  private final CompanyRepository companyRepository;
  private final CompanyAddressRepository companyAddressRepository;
  private final UserService userService;
  private final EmailService emailService;
  private final BCryptPasswordEncoder passwordEncoder;
  private final String ownerEmail;
  private final String appBaseUrl;

  /** Wires Company lifecycle services and the address repository used for initial defaults. */
  public CompanyService(CompanyRepository companyRepository,
      CompanyAddressRepository companyAddressRepository, UserService userService,
      EmailService emailService, @Value("${app.owner.email}") String ownerEmail,
      @Value("${app.base.url}") String appBaseUrl) {
    this.companyRepository = companyRepository;
    this.companyAddressRepository = companyAddressRepository;
    this.userService = userService;
    this.emailService = emailService;
    this.ownerEmail = ownerEmail;
    this.appBaseUrl = appBaseUrl;
    this.passwordEncoder = new BCryptPasswordEncoder();
  }

  /**
   * Registers a tenant and its initial active dual-default address for later address completion.
   *
   * @param company Company object with at least name field
   * @return Created Company entity
   */
  @Transactional
  public Company registerCompany(Company company) {
    // Validate company name is unique
    if (companyRepository.findByName(company.getName()).isPresent()) {
      throw new IllegalArgumentException(
          "Company with name '" + company.getName() + "' already exists");
    }

    // Set default values
    company.setActive(true);
    company.setApprovalStatus(CompanyApprovalStatus.PENDING);
    company.setApprovedAt(null);
    company.setApprovedBy(null);

    Company savedCompany = companyRepository.save(company);
    seedInitialAddress(savedCompany);
    return savedCompany;
  }

  /**
   * Register new company with first admin user (owner) in a single transaction. Creates company and
   * automatically creates admin user with hashed password. Admin user receives verification email.
   *
   * @param company Company with name
   * @param adminUser First admin user (username, email, password will be hashed)
   * @return Registered company
   */
  @Transactional
  public Company registerCompanyWithAdmin(Company company, User adminUser) {
    String normalizedMobile = PhoneNumberUtils
        .normalizeRequiredInternational(adminUser.getMobileNumber(), "Owner mobile number");

    // Step 1: Validate company name is unique
    if (companyRepository.findByName(company.getName()).isPresent()) {
      throw new IllegalArgumentException(
          "Company with name '" + company.getName() + "' already exists");
    }

    // Step 2: Validate admin user details
    if (userService.findByUsername(adminUser.getUsername()) != null) {
      throw new IllegalArgumentException(
          "Username '" + adminUser.getUsername() + "' already exists!");
    }

    if (userService.findByEmail(adminUser.getEmail()) != null) {
      throw new IllegalArgumentException(
          "Email '" + adminUser.getEmail() + "' already registered!");
    }

    if (userService.findByMobileNumber(normalizedMobile) != null) {
      throw new IllegalArgumentException(
          "Mobile number '" + normalizedMobile + "' is already registered!");
    }

    // Step 3: Create and save company FIRST
    company.setActive(true);
    company.setApprovalStatus(CompanyApprovalStatus.PENDING);
    company.setApprovedAt(null);
    company.setApprovedBy(null);
    Company savedCompany = companyRepository.save(company);
    seedInitialAddress(savedCompany);

    // Step 4: Prepare admin user
    adminUser.setCompany(savedCompany); // Assign to company (MUST be set BEFORE saving)
    adminUser.setMobileNumber(normalizedMobile);
    adminUser.setRole("ADMIN"); // First user is admin
    adminUser.setEnabled(false); // Requires email verification
    adminUser.setAccountActive(true);
    adminUser.setPassword(passwordEncoder.encode(adminUser.getPassword())); // Hash password

    // Step 5: Save user with company and send verification email
    // Uses saveUserWithCompany to avoid double-hashing password
    User savedAdminUser = userService.saveUserWithCompany(adminUser);

    notifyOwnerOfNewCompany(savedCompany, savedAdminUser);

    return savedCompany;
  }

  private void notifyOwnerOfNewCompany(Company company, User adminUser) {
    if (ownerEmail == null || ownerEmail.isBlank()) {
      log.warn("Owner email is not configured; skipping owner notification for company: {}",
          company.getName());
      return;
    }

    String reviewUrl = appBaseUrl + "/owner/companies";
    try {
      emailService.sendNewCompanyRegistrationNotification(ownerEmail, company, adminUser,
          reviewUrl);
    } catch (Exception ex) {
      log.warn("Company registration succeeded but owner notification failed for company: {}",
          company.getName(), ex);
    }
  }

  /**
   * Get company by ID
   */
  public Optional<Company> getCompanyById(Long id) {
    return companyRepository.findById(id);
  }

  /** Loads company display fields and explicitly hydrates logo/signature assets for asset views. */
  public Optional<Company> getCompanyWithAssets(Long id) {
    return companyRepository.findById(id).map(company -> {
      companyRepository.findAssetsByCompanyId(id).ifPresent(assets -> {
        company.setLogoData(assets.getLogoData());
        company.setLogoContentType(assets.getLogoContentType());
        company.setSignatureData(assets.getSignatureData());
        company.setSignatureContentType(assets.getSignatureContentType());
      });
      return company;
    });
  }

  /**
   * Get company by name
   */
  public Optional<Company> getCompanyByName(String name) {
    return companyRepository.findByName(name);
  }

  /**
   * Get all companies (ADMIN only)
   */
  public List<Company> getAllCompanies() {
    return companyRepository.findAll();
  }

  /**
   * Deactivate a company (soft delete) This prevents new logins but preserves data
   */
  public Company deactivateCompany(Long companyId) {
    Company company = companyRepository.findById(companyId).orElseThrow(
        () -> new IllegalArgumentException("Company with ID " + companyId + " not found"));

    boolean wasActive = company.isActive();
    company.setActive(false);
    Company savedCompany = companyRepository.save(company);
    if (wasActive) {
      notifyCompanyAccessRevoked(savedCompany);
    }
    return savedCompany;
  }

  /**
   * Activate a company
   */
  public Company activateCompany(Long companyId) {
    Company company = companyRepository.findById(companyId).orElseThrow(
        () -> new IllegalArgumentException("Company with ID " + companyId + " not found"));

    boolean wasActive = company.isActive();
    company.setActive(true);
    Company savedCompany = companyRepository.save(company);
    if (!wasActive) {
      notifyCompanyAccessRestored(savedCompany);
    }
    return savedCompany;
  }

  /**
   * Update company details
   */
  @Transactional
  public Company updateCompany(Long companyId, Company updatedCompany) {
    Company company = companyRepository.findById(companyId).orElseThrow(
        () -> new IllegalArgumentException("Company with ID " + companyId + " not found"));

    if (updatedCompany.getName() != null && !updatedCompany.getName().isEmpty()) {
      // Check if new name is already taken
      Optional<Company> existingCompany = companyRepository.findByName(updatedCompany.getName());
      if (existingCompany.isPresent() && !existingCompany.get().getId().equals(companyId)) {
        throw new IllegalArgumentException(
            "Company with name '" + updatedCompany.getName() + "' already exists");
      }
      company.setName(updatedCompany.getName());
    }

    // Update bio (can be null or empty)
    company.setBio(updatedCompany.getBio());

    // Update GSTN (can be null or empty)
    company.setGstn(updatedCompany.getGstn());

    // Update state (can be null)
    company.setState(updatedCompany.getState());

    // Update address (can be null or empty)
    company.setAddress(updatedCompany.getAddress());

    // Update logo data (can be null or empty)
    if (updatedCompany.getLogoData() != null) {
      company.setLogoData(updatedCompany.getLogoData());
      company.setLogoContentType(updatedCompany.getLogoContentType());
    }

    // Update signature data (can be null or empty)
    if (updatedCompany.getSignatureData() != null) {
      company.setSignatureData(updatedCompany.getSignatureData());
      company.setSignatureContentType(updatedCompany.getSignatureContentType());
    }

    Company savedCompany = companyRepository.save(company);
    if (updatedCompany.getLogoData() != null) {
      companyRepository.updateLogoAsset(companyId, updatedCompany.getLogoData(),
          updatedCompany.getLogoContentType());
    }
    if (updatedCompany.getSignatureData() != null) {
      companyRepository.updateSignatureAsset(companyId, updatedCompany.getSignatureData(),
          updatedCompany.getSignatureContentType());
    }
    return savedCompany;
  }

  public List<Company> getPendingCompanies() {
    return companyRepository
        .findByApprovalStatusOrderByCreatedAtDesc(CompanyApprovalStatus.PENDING);
  }

  public long getPendingCompanyCount() {
    return companyRepository.countByApprovalStatus(CompanyApprovalStatus.PENDING);
  }

  public Company approveCompany(Long companyId, String ownerUsername) {
    Company company = companyRepository.findById(companyId).orElseThrow(
        () -> new IllegalArgumentException("Company with ID " + companyId + " not found"));
    company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
    company.setApprovedAt(LocalDateTime.now());
    company.setApprovedBy(ownerUsername);
    Company approvedCompany = companyRepository.save(company);
    notifyCompanyApproval(approvedCompany);
    return approvedCompany;
  }

  public Company rejectCompany(Long companyId, String ownerUsername) {
    Company company = companyRepository.findById(companyId).orElseThrow(
        () -> new IllegalArgumentException("Company with ID " + companyId + " not found"));
    company.setApprovalStatus(CompanyApprovalStatus.REJECTED);
    company.setApprovedAt(LocalDateTime.now());
    company.setApprovedBy(ownerUsername);
    company.setActive(false);
    Company rejectedCompany = companyRepository.save(company);
    notifyCompanyRejection(rejectedCompany);
    return rejectedCompany;
  }

  /**
   * Hard delete a company and all its associated data (users, orders, clients, vendors). The DB
   * foreign keys use ON DELETE CASCADE so all child records are removed automatically.
   */
  @Transactional
  public void deleteCompany(Long companyId) {
    if (!companyRepository.existsById(companyId)) {
      throw new IllegalArgumentException("Company with ID " + companyId + " not found");
    }
    companyRepository.deleteById(companyId);
  }

  public boolean canUsersLogin(Company company) {
    return company != null && company.isActive()
        && CompanyApprovalStatus.APPROVED.equals(company.getApprovalStatus());
  }

  /** Creates the initial active dual-default address for a newly registered Company. */
  private void seedInitialAddress(Company company) {
    CompanyAddress address = new CompanyAddress();
    address.setCompany(company);
    address.setNickname("Legacy Address");
    address.setAddressLine1(company.getAddress());
    address.setState(company.getState());
    address.setGstin(company.getGstn());
    address.setCountry("India");
    address.setActive(true);
    address.setDefaultBillTo(true);
    address.setDefaultShipTo(true);
    companyAddressRepository.save(address);
  }

  /**
   * Set the monthly subscription fee for a company. Only the owner should call this.
   */
  public Company setMonthlyFee(Long companyId, BigDecimal fee) {
    Company company = companyRepository.findById(companyId).orElseThrow(
        () -> new IllegalArgumentException("Company with ID " + companyId + " not found"));
    company.setMonthlyFee(fee);
    return companyRepository.save(company);
  }

  private void notifyCompanyApproval(Company company) {
    User primaryAdmin = resolvePrimaryAdmin(company, "approved");
    if (primaryAdmin == null) {
      return;
    }

    String loginUrl = appBaseUrl + "/login";
    try {
      emailService.sendCompanyApprovedWelcomeEmail(primaryAdmin.getEmail(), company, primaryAdmin,
          loginUrl);
    } catch (Exception ex) {
      log.warn("Company approved but welcome email failed for company: {}", company.getName(), ex);
    }
  }

  private void notifyCompanyRejection(Company company) {
    User primaryAdmin = resolvePrimaryAdmin(company, "rejected");
    if (primaryAdmin == null) {
      return;
    }

    try {
      emailService.sendCompanyRejectedEmail(primaryAdmin.getEmail(), company, primaryAdmin);
    } catch (Exception ex) {
      log.warn("Company rejected but notification email failed for company: {}", company.getName(),
          ex);
    }
  }

  private void notifyCompanyAccessRevoked(Company company) {
    User primaryAdmin = resolvePrimaryAdmin(company, "suspended");
    if (primaryAdmin == null) {
      return;
    }

    String loginUrl = appBaseUrl + "/login";
    try {
      emailService.sendCompanyAccessRevokedEmail(primaryAdmin.getEmail(), company, primaryAdmin,
          loginUrl);
    } catch (Exception ex) {
      log.warn("Company suspended but notification email failed for company: {}", company.getName(),
          ex);
    }
  }

  private void notifyCompanyAccessRestored(Company company) {
    User primaryAdmin = resolvePrimaryAdmin(company, "restored");
    if (primaryAdmin == null) {
      return;
    }

    String loginUrl = appBaseUrl + "/login";
    try {
      emailService.sendCompanyAccessRestoredEmail(primaryAdmin.getEmail(), company, primaryAdmin,
          loginUrl);
    } catch (Exception ex) {
      log.warn("Company restored but notification email failed for company: {}", company.getName(),
          ex);
    }
  }

  private User resolvePrimaryAdmin(Company company, String action) {
    User primaryAdmin = userService.findPrimaryAdminByCompanyId(company.getId());
    if (primaryAdmin == null || primaryAdmin.getEmail() == null
        || primaryAdmin.getEmail().isBlank()) {
      log.warn("No primary admin email found for {} company: {}", action, company.getName());
      return null;
    }
    return primaryAdmin;
  }
}
