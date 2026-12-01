package com.smartxerox.document.service;

import com.smartxerox.document.dto.DocumentResponse;
import com.smartxerox.document.entity.DocumentRecord;
import com.smartxerrox.document.enums.DocumentScanStatus;
import com.smartxerox.document.repository.DocumentRepository;
import com.smartxerrox.document.scanner.MalwareScanner;
import com.smartxerrox.document.scanner.ScanResult;
import com.smartxerrox.document.scanner.ScannerUnavailableException;
import com.smartxerrox.document.storage.PrivateFileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

@Service
@Transactional
public class DocumentService {
    private final DocumentRepository repository;
    private final PdfValidator validator;
    private final MalwareScanner scanner;
    private final PrivateFileStorage storage;
    private final long maxSizeBytes;

    public DocumentService(DocumentRepository repository, PdfValidator validator, MalwareScanner scanner,
                          PrivateFileStorage storage,
                          @Value("${smartxerox.document.max-size-bytes:20971520}") long maxSizeBytes) {
        this.repository = repository;
        this.validator = validator;
        this.scanner = scanner;
        this.storage = storage;
        this.maxSizeBytes = maxSizeBytes;
    }

    public DocumentResponse upload(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new InvalidDocumentException("A file is required");
        if (file.getSize() > maxSizeBytes) throw new InvalidDocumentException("File exceeds the maximum allowed size");
        String originalName = safeFilename(file.getOriginalFilename());
        if (!originalName.toLowerCase().endsWith(".pdf")) throw new InvalidDocumentException("Only PDF files are accepted");
        String contentType = file.getContentType();
        if (contentType != null && !contentType.equalsIgnoreCase("application/pdf")
                && !contentType.equalsIgnoreCase("application/octet-stream")) {
            throw new InvalidDocumentException("Unsupported content type");
        }
        byte[] content;
        try { content = file.getBytes(); }
        catch (IOException e) { throw new InvalidDocumentException("Unable to read uploaded file", e); }

        PdfValidationResult pdf = validator.validate(content);
        String hash = sha256(content);
        ScanResult scan = scanner.scan(content); // Fail closed: scanner exceptions stop the upload.
        UUID id = UUID.randomUUID();
        DocumentRecord record = new DocumentRecord();
        record.setId(id);
        record.setOriginalName(originalName);
        record.setMediaType("application/pdf");
        record.setFileSize(content.length);
        record.setSha256(hash);
        record.setPageCount(pdf.pageCount());

        String storageKey;
        if (scan == ScanResult.INFECTED) {
            record.setScanStatus(DocumentScanStatus.INFECTED);
            storageKey = storage.storeQuarantine(id, content);
        } else {
            record.setScanStatus(DocumentScanStatus.CLEAN);
            storageKey = storage.storeClean(id, content);
        }
        record.setStorageKey(storageKey);
        try {
            return toResponse(repository.save(record));
        } catch (RuntimeException e) {
            storage.delete(storageKey);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public byte[] download(UUID id) {
        DocumentRecord record = find(id);
        if (record.getScanStatus() != DocumentScanStatus.CLEAN) {
            throw new DocumentAccessException("Document is not cleared for download");
        }
        return storage.read(record.getStorageKey());
    }

    public void delete(UUID id) {
        DocumentRecord record = find(id);
        storage.delete(record.getStorageKey());
        repository.delete(record);
    }

    private DocumentRecord find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new DocumentNotFoundException("Document not found"));
    }

    private String safeFilename(String filename) {
        if (filename == null || filename.isBlank()) throw new InvalidDocumentException("Filename is required");
        String normalized = filename.replace('\\', '/');
        normalized = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        normalized = normalized.replaceAll("[^A-Za-z0-9._ -]", "_");
        if (normalized.isBlank() || normalized.length() > 255) throw new InvalidDocumentException("Invalid filename");
        return normalized;
    }

    private String sha256(byte[] content) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content)); }
        catch (Exception e) { throw new IllegalStateException("SHA-256 is unavailable", e); }
    }

    private DocumentResponse toResponse(DocumentRecord r) {
        return new DocumentResponse(r.getId(), r.getOriginalName(), r.getMediaType(), r.getFileSize(),
                r.getSha256(), r.getPageCount(), r.getScanStatus(), r.getCreatedAt());
    }
}
