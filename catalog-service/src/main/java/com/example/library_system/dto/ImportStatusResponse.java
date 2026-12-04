package com.example.library_system.dto;

import java.time.LocalDateTime;

public record ImportStatusResponse(Long executionId,
                                   String fileName,
                                   String status,
                                   String exitCode,
                                   String exitMessage,
                                   String launchedBy,
                                   LocalDateTime startTime,
                                   LocalDateTime endTime,
                                   long readCount,
                                   long writeCount,
                                   long filterCount,
                                   long skipCount,
                                   long readSkipCount,
                                   long processSkipCount,
                                   long commitCount,
                                   long rollbackCount) {
}
