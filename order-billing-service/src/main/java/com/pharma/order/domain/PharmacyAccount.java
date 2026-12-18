package com.pharma.order.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pharmacy_accounts")
public class PharmacyAccount {

    @Id
    private UUID id;

    @Column(name = "legal_name", nullable = false, length = 140)
    private String legalName;

    @Column(name = "branch_code", nullable = false, unique = true, length = 40)
    private String branchCode;

    @Column(name = "drug_license_number", nullable = false, unique = true, length = 80)
    private String drugLicenseNumber;

    @Column(nullable = false, length = 25)
    private String gstin;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_status", nullable = false, length = 24)
    private PharmacyKycStatus kycStatus;

    @Column(name = "credit_limit", nullable = false, precision = 14, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "active_credit_hold", nullable = false, precision = 14, scale = 2)
    private BigDecimal activeCreditHold;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PharmacyAccount() {}

    public PharmacyAccount(UUID id, String legalName, String branchCode,
                           String drugLicenseNumber, String gstin,
                           PharmacyKycStatus kycStatus, BigDecimal creditLimit) {
        this.id = id;
        this.legalName = legalName;
        this.branchCode = branchCode;
        this.drugLicenseNumber = drugLicenseNumber;
        this.gstin = gstin;
        this.kycStatus = kycStatus != null ? kycStatus : PharmacyKycStatus.PENDING_KYC;
        this.creditLimit = creditLimit != null ? creditLimit : BigDecimal.ZERO;
        this.activeCreditHold = BigDecimal.ZERO;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public BigDecimal getAvailableCredit() {
        BigDecimal avail = creditLimit.subtract(activeCreditHold);
        return avail.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : avail;
    }

    public void placeCreditHold(BigDecimal amount) {
        if (kycStatus != PharmacyKycStatus.ACTIVE) {
            throw new IllegalStateException("Pharmacy KYC status is " + kycStatus + "; only ACTIVE pharmacies can place orders");
        }
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Credit hold amount cannot be negative");
        }
        BigDecimal nextHold = activeCreditHold.add(amount);
        if (nextHold.compareTo(creditLimit) > 0) {
            throw new IllegalStateException(
                    "Insufficient credit limit: requested hold " + amount
                            + ", available credit " + getAvailableCredit());
        }
        this.activeCreditHold = nextHold;
        this.updatedAt = Instant.now();
    }

    public void releaseCreditHold(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal nextHold = activeCreditHold.subtract(amount);
        this.activeCreditHold = nextHold.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : nextHold;
        this.updatedAt = Instant.now();
    }

    public void updateKycStatus(PharmacyKycStatus status) {
        this.kycStatus = status;
        this.updatedAt = Instant.now();
    }

    public void updateCreditLimit(BigDecimal newLimit) {
        if (newLimit == null || newLimit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Credit limit must be zero or positive");
        }
        this.creditLimit = newLimit;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getLegalName() { return legalName; }
    public String getBranchCode() { return branchCode; }
    public String getDrugLicenseNumber() { return drugLicenseNumber; }
    public String getGstin() { return gstin; }
    public PharmacyKycStatus getKycStatus() { return kycStatus; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public BigDecimal getActiveCreditHold() { return activeCreditHold; }
}