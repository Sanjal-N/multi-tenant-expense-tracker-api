package com.expensetracker.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction for storing expense receipt files (implemented by Amazon S3).
 */
public interface ReceiptStorageService {

    record StoredReceipt(String key, String filename, String contentType) {
    }

    record ReceiptDownload(byte[] content, String filename, String contentType) {
    }

    StoredReceipt upload(Long userId, Long expenseId, MultipartFile file);

    ReceiptDownload download(String key, String filename, String contentType);

    void delete(String key);
}
