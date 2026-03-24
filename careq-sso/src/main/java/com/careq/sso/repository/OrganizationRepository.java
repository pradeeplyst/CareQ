package com.careq.sso.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.careq.sso.model.Organization;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
	boolean existsByCode(String code);
}
