package com.secretcenter.repository;

import com.secretcenter.entity.SecretCredential;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SecretCredentialRepository extends JpaRepository<SecretCredential, Long> {

    boolean existsByName(String name);

    Optional<SecretCredential> findByName(String name);
}
