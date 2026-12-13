package com.expensetracker.service;

import com.expensetracker.config.AwsS3Properties;
import com.expensetracker.exception.BadRequestException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.aws.s3", name = "enabled", havingValue = "true")
public class S3ReceiptStorageService implements ReceiptStorageService {

    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "application/pdf"
    );

    private final S3Client s3Client;
    private final AwsS3Properties properties;

    @PostConstruct
    void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(properties.bucket()).build());
        } catch (NoSuchBucketException ex) {
            log.info("Creating S3 bucket '{}'", properties.bucket());
            s3Client.createBucket(CreateBucketRequest.builder().bucket(properties.bucket()).build());
        } catch (Exception ex) {
            log.warn("Could not verify S3 bucket '{}' at startup: {}", properties.bucket(), ex.getMessage());
        }
    }

    @Override
    public StoredReceipt upload(Long userId, Long expenseId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Receipt file must not be empty");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BadRequestException("Receipt file must not exceed 5 MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new BadRequestException("Unsupported file type. Allowed: JPEG, PNG, WebP, PDF");
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String key = "users/%d/expenses/%d/%s-%s".formatted(userId, expenseId, UUID.randomUUID(), originalName);

        try {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key)
                            .contentType(contentType)
                            .build(),
                    RequestBody.fromBytes(file.getBytes()));
            return new StoredReceipt(key, originalName, contentType);
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read uploaded receipt file");
        }
    }

    @Override
    public ReceiptDownload download(String key, String filename, String contentType) {
        ResponseBytes<GetObjectResponse> objectBytes = s3Client.getObjectAsBytes(
                GetObjectRequest.builder()
                        .bucket(properties.bucket())
                        .key(key)
                        .build());
        return new ReceiptDownload(objectBytes.asByteArray(), filename, contentType);
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build());
    }

    static String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "receipt";
        }
        String base = raw.replace("\\", "/");
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        String cleaned = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isBlank() ? "receipt" : cleaned;
    }
}
