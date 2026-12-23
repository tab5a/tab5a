-- V28__add_vendor_kyc_and_whatsapp_verification.sql
-- Adds WhatsApp Reverse OTP phone verification and private KYC document tracking
-- (National ID front/back + selfie holding ID) for vendor onboarding applications.
-- All new columns on vendor_applications are nullable for backward compatibility with legacy rows.

-- One column per statement so the H2 test database (MySQL mode) accepts it too.
ALTER TABLE vendor_applications ADD COLUMN phone_verified_at TIMESTAMP(6) NULL;
ALTER TABLE vendor_applications ADD COLUMN national_id_front_key VARCHAR(255) NULL;
ALTER TABLE vendor_applications ADD COLUMN national_id_back_key VARCHAR(255) NULL;
ALTER TABLE vendor_applications ADD COLUMN selfie_key VARCHAR(255) NULL;

CREATE TABLE IF NOT EXISTS vendor_kyc_documents (
    id VARCHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    application_id BIGINT NULL,
    document_type VARCHAR(30) NOT NULL,
    object_key VARCHAR(255) NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    size_bytes BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_kyc_documents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_vendor_kyc_documents_app FOREIGN KEY (application_id) REFERENCES vendor_applications(id) ON DELETE RESTRICT,

    INDEX idx_vendor_kyc_user_app_type (user_id, application_id, document_type),
    INDEX idx_vendor_kyc_application (application_id)
);

CREATE TABLE IF NOT EXISTS phone_verification_challenges (
    id VARCHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    verified_at TIMESTAMP(6) NULL,
    consumed_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT fk_phone_verification_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,

    INDEX idx_phone_verif_code_status (code_hash, status),
    INDEX idx_phone_verif_user_phone_status (user_id, phone_number, status)
);
