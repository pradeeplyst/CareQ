package com.careq.api.service;

import com.careq.api.model.RoundRobinIndex;
import com.careq.api.model.User;
import com.careq.api.repository.RoundRobinIndexRepository;
import com.careq.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RoundRobinService {

    private final RoundRobinIndexRepository indexRepository;
    private final UserRepository userRepository;

    @Transactional
    public String getNextUserForRole(String role) {
        // In a real system, you'd fetch users from Keycloak or a user-service with
        // roles.
        // For this implementation, we'll assume UserRepository contains all relevant
        // users
        // and filter by role if it were available. Since our User model is simple,
        // we'll just use the available users.

        List<String> emails = userRepository.findAll().stream()
                .map(User::getEmail)
                .filter(java.util.Objects::nonNull)
                .sorted()
                .toList();

        if (emails.isEmpty()) {
            return "system-default@careq.com";
        }

        RoundRobinIndex rrIndex = indexRepository.findById(role)
                .orElse(new RoundRobinIndex(role, -1));

        int nextIndex = (rrIndex.getLastIndex() + 1) % emails.size();
        rrIndex.setLastIndex(nextIndex);
        indexRepository.save(rrIndex);

        return emails.get(nextIndex);
    }
}
