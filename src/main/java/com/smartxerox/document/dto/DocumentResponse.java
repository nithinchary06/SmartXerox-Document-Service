package com.smartxerox.document.dto;

import com.smartxerox.document.enums.DocumentScanStatus;
import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(UUID id, String originalName, String mediaType, long fileSize,
                              String sha256, int pageCount, DocumentScanStatus scanStatus,
                              Instant createdAt) {}
