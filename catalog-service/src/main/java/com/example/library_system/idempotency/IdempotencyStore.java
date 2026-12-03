package com.example.library_system.idempotency;

import com.example.library_system.entity.IdempotencyRecord;
import com.example.library_system.repository.IdempotencyRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class IdempotencyStore {

    private final IdempotencyRecordRepository repository;
    private final Clock clock;

    public Optional<IdempotencyRecord> find(String ownerName, String key) {
        return repository.findByOwnerNameAndIdempotencyKey(ownerName, key);
    }

    public Optional<IdempotencyRecord> reserve(String ownerName, String key, String method, String path,
                                               String requestHash) {
        IdempotencyRecord record = new IdempotencyRecord();
        record.setOwnerName(ownerName);
        record.setIdempotencyKey(key);
        record.setRequestMethod(method);
        record.setRequestPath(path);
        record.setRequestHash(requestHash);
        record.setStatus(IdempotencyRecord.IN_PROGRESS);
        record.setCreatedAt(LocalDateTime.now(clock));
        try {
            return Optional.of(repository.saveAndFlush(record));
        } catch (DataIntegrityViolationException alreadyReserved) {
            return Optional.empty();
        }
    }

    public void complete(IdempotencyRecord record, int responseStatus, String contentType, String body) {
        record.setStatus(IdempotencyRecord.COMPLETED);
        record.setResponseStatus(responseStatus);
        record.setResponseContentType(contentType);
        record.setResponseBody(body);
        repository.save(record);
    }

    public void release(IdempotencyRecord record) {
        repository.deleteById(record.getId());
    }

    @Transactional
    public int removeCreatedBefore(LocalDateTime threshold) {
        return repository.deleteCreatedBefore(threshold);
    }
}
