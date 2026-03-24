package com.careq.api.repository;

import com.careq.api.model.RoundRobinIndex;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoundRobinIndexRepository extends JpaRepository<RoundRobinIndex, String> {
}
