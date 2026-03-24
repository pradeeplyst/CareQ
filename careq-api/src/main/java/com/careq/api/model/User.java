package com.careq.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.Immutable;

import java.util.UUID;

@Entity
@Table(name = "\"user\"") // Quotes required because user is a reserved keyword in Postgres
@Data
@Immutable // Read-only access from this module
public class User {

    @Id
    private UUID id;

    private String email;
}
