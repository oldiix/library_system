package com.example.library_system.repository;

import com.example.library_system.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByOwnerNameAndIdempotencyKey(String ownerName, String idempotencyKey);
}
