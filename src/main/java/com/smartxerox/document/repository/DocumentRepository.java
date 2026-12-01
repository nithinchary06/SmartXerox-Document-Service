package com.smartxerox.document.repository;

import com.smartxerox.document.entity.DocumentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<DocumentRecord, UUID> {}
