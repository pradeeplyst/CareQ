package com.careq.sso.repository;

import com.careq.sso.model.Patient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID> {
    Optional<Patient> findByUserId(UUID userId);
    Optional<Patient> findByMedicalRecordNumber(String medicalRecordNumber);
    long countByOrganizationId(UUID organizationId);
}
