package com.expensetracker.integration;

import com.expensetracker.service.ReceiptStorageService;
import com.expensetracker.service.ReceiptStorageService.ReceiptDownload;
import com.expensetracker.service.ReceiptStorageService.StoredReceipt;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExpenseReceiptIntegrationTest extends AbstractIntegrationTest {

    @MockBean
    private ReceiptStorageService receiptStorageService;

    @Test
    void ownerCanUploadDownloadAndDeleteReceiptWithTenantIsolation() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        long catId = categoryId(alice, "Food & Dining");
        long expenseId = createExpense(alice, catId, "32.50", "2026-04-10");

        MockMultipartFile file = new MockMultipartFile(
                "file", "receipt.png", "image/png", "png-content".getBytes());
        when(receiptStorageService.upload(any(), eq(expenseId), any()))
                .thenReturn(new StoredReceipt("users/1/expenses/" + expenseId + "/receipt.png", "receipt.png", "image/png"));
        when(receiptStorageService.download("users/1/expenses/" + expenseId + "/receipt.png", "receipt.png", "image/png"))
                .thenReturn(new ReceiptDownload("png-content".getBytes(), "receipt.png", "image/png"));

        mockMvc.perform(multipart("/api/v1/expenses/" + expenseId + "/receipt")
                        .file(file)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasReceipt").value(true))
                .andExpect(jsonPath("$.receiptFilename").value("receipt.png"));

        // Bob cannot access Alice's receipt -> 404
        mockMvc.perform(authed(get("/api/v1/expenses/" + expenseId + "/receipt"), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(delete("/api/v1/expenses/" + expenseId + "/receipt"), bob))
                .andExpect(status().isNotFound());

        // Alice downloads receipt
        mockMvc.perform(authed(get("/api/v1/expenses/" + expenseId + "/receipt"), alice))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"receipt.png\""))
                .andExpect(content().bytes("png-content".getBytes()));

        // Alice deletes receipt
        mockMvc.perform(authed(delete("/api/v1/expenses/" + expenseId + "/receipt"), alice))
                .andExpect(status().isNoContent());

        verify(receiptStorageService).delete("users/1/expenses/" + expenseId + "/receipt.png");
    }
}
