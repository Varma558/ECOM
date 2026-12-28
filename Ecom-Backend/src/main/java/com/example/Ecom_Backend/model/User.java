package com.example.Ecom_Backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "keycloak_id", unique = true, length = 255)
    private String keycloakId;

    @Column(unique = true, length = 255)
    private String email;

    @Column(name = "display_name", length = 255)
    private String displayName;

    public User(String keycloakId, String email, String displayName) {
        this.keycloakId = keycloakId;
        this.email = email;
        this.displayName = displayName;
    }
}
