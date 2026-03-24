package com.careq.sso.repository;

import com.careq.sso.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    // Find by email
    Optional<User> findByEmail(String email);

    // Find by phone number
    Optional<User> findByPhoneNumber(String phoneNumber);


    // Check for uniqueness
    boolean existsByEmail(String email);
    boolean existsByPhoneNumber(String phoneNumber);
}
