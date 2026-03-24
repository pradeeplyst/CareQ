package com.careq.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "t_round_robin_index", schema = "app")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RoundRobinIndex {
    @Id
    private String role; // DOCTOR, NURSE
    private int lastIndex;
}
