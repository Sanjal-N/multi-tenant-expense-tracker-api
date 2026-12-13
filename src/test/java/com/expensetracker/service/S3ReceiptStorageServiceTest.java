package com.expensetracker.service;

import com.expensetracker.config.AwsS3Properties;
import com.expensetracker.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3ReceiptStorageServiceTest {

    @Mock
    private S3Client s3Client;

    private S3ReceiptStorageService service;

    @BeforeEach
    void setUp() {
        AwsS3Properties props = new AwsS3Properties(true, "test-bucket", "us-east-1", "", "", "", false);
        service = new S3ReceiptStorageService(s3Client, props);
    }

    @Test
    void uploadsReceiptUnderTenantScopedKey() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "../invoice 2026.pdf", "application/pdf", "pdf-bytes".getBytes());

        ReceiptStorageService.StoredReceipt stored = service.upload(7L, 42L, file);

        assertThat(stored.key()).startsWith("users/7/expenses/42/").endsWith("-invoice_2026.pdf");
        assertThat(stored.filename()).isEqualTo("invoice_2026.pdf");
        assertThat(stored.contentType()).isEqualTo("application/pdf");

        ArgumentCaptor<PutObjectRequest> req = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(req.capture(), any(RequestBody.class));
        assertThat(req.getValue().bucket()).isEqualTo("test-bucket");
        assertThat(req.getValue().key()).isEqualTo(stored.key());
        assertThat(req.getValue().contentType()).isEqualTo("application/pdf");
    }

    @Test
    void rejectsEmptyOrUnsupportedFiles() {
        MockMultipartFile empty = new MockMultipartFile("file", "a.png", "image/png", new byte[0]);
        MockMultipartFile exe = new MockMultipartFile("file", "bad.exe", "application/octet-stream", "x".getBytes());

        assertThatThrownBy(() -> service.upload(1L, 1L, empty)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.upload(1L, 1L, exe)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(s3Client);
    }

    @Test
    void downloadsAndDeletesFromBucket() {
        ResponseBytes<GetObjectResponse> response = ResponseBytes.fromByteArray(
                GetObjectResponse.builder().build(), "img-data".getBytes());
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(response);

        ReceiptStorageService.ReceiptDownload download = service.download("users/1/expenses/2/r.png", "r.png", "image/png");
        assertThat(download.content()).isEqualTo("img-data".getBytes());
        assertThat(download.filename()).isEqualTo("r.png");

        service.delete("users/1/expenses/2/r.png");
        verify(s3Client).deleteObject(DeleteObjectRequest.builder()
                .bucket("test-bucket").key("users/1/expenses/2/r.png").build());
    }

    @Test
    void createsMissingBucketOnStartup() {
        when(s3Client.headBucket(any(HeadBucketRequest.class)))
                .thenThrow(NoSuchBucketException.builder().message("missing").build());

        service.ensureBucketExists();

        verify(s3Client).createBucket(CreateBucketRequest.builder().bucket("test-bucket").build());
    }
}
