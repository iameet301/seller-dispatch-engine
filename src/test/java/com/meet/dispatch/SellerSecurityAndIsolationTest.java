package com.meet.dispatch;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SellerSecurityAndIsolationTest {

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    @Test
    void shouldRejectUnauthenticatedRequestsToProtectedEndpoints() throws Exception {
        for (String path : new String[]{"/api/auth/me", "/api/batches", "/api/inventory/analytics"}) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + path))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            assertTrue(
                    response.statusCode() == 401 || response.statusCode() == 403,
                    "Expected 401 or 403 for unauthenticated " + path + " but got " + response.statusCode()
            );
        }
    }

    @Test
    void shouldEnforceStrictMultiSellerDataIsolation() throws Exception {
        String emailA = "seller-a-" + UUID.randomUUID() + "@test.com";
        String emailB = "seller-b-" + UUID.randomUUID() + "@test.com";

        String tokenA = registerSeller("Seller A Store", emailA, "password123");
        String tokenB = registerSeller("Seller B Store", emailB, "password123");

        // Verify Seller A's token resolves to Seller A
        HttpResponse<String> meResponse = getWithToken("/api/auth/me", tokenA);
        assertEquals(200, meResponse.statusCode());
        assertTrue(meResponse.body().contains(emailA));

        // Seller A uploads a shipping label PDF batch
        byte[] pdfBytes = createSampleMeeshoPdf("ORD-ISO-" + UUID.randomUUID());
        HttpResponse<String> uploadResponse = uploadBatchPdf(tokenA, pdfBytes, "isolation-test.pdf");
        assertEquals(201, uploadResponse.statusCode(), "Upload failed: " + uploadResponse.body());

        Long batchId = extractLongField(uploadResponse.body(), "batchId", "id");
        assertNotNull(batchId, "Could not find batchId in response: " + uploadResponse.body());

        // Seller A can read their own batch
        assertEquals(200, getWithToken("/api/batches/" + batchId, tokenA).statusCode());

        // Seller B MUST NOT access Seller A's batch, pick-list, or 4x6 thermal labels
        assertEquals(404, getWithToken("/api/batches/" + batchId, tokenB).statusCode());
        assertEquals(404, getWithToken("/api/batches/" + batchId + "/pick-list", tokenB).statusCode());
        assertEquals(404, getWithToken("/api/batches/" + batchId + "/thermal-labels", tokenB).statusCode());
    }

    @Test
    void shouldBlockDuplicatePdfUploadViaSha256() throws Exception {
        String email = "seller-dup-" + UUID.randomUUID() + "@test.com";
        String token = registerSeller("Duplicate Guard Store", email, "password123");

        byte[] pdfBytes = createSampleMeeshoPdf("ORD-DUP-" + UUID.randomUUID());

        // First upload succeeds
        HttpResponse<String> firstUpload = uploadBatchPdf(token, pdfBytes, "meesho-batch.pdf");
        assertEquals(201, firstUpload.statusCode(), "First upload failed: " + firstUpload.body());

        // Re-uploading exact same PDF bytes must be rejected (409 Conflict or 400 Bad Request)
        HttpResponse<String> duplicateUpload = uploadBatchPdf(token, pdfBytes, "meesho-batch.pdf");
        assertTrue(
                duplicateUpload.statusCode() == 409 || duplicateUpload.statusCode() == 400,
                "Expected 409/400 on duplicate SHA-256 PDF upload but got "
                        + duplicateUpload.statusCode() + ": " + duplicateUpload.body()
        );
    }

    private String registerSeller(String businessName, String email, String password) throws Exception {
        String payload = """
                {
                  "businessName": "%s",
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(businessName, email, password);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/api/auth/register"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, response.statusCode(), "Registration failed: " + response.body());

        String token = extractStringField(response.body(), "token", "accessToken", "jwt");
        assertNotNull(token, "JWT token missing from register response: " + response.body());
        return token;
    }

    private HttpResponse<String> getWithToken(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> uploadBatchPdf(String token, byte[] pdfBytes, String fileName) throws Exception {
        String boundary = "----SellerDispatchBoundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        baos.write("Content-Disposition: form-data; name=\"marketplace\"\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        baos.write("MEESHO\r\n".getBytes(StandardCharsets.UTF_8));

        baos.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        baos.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + fileName + "\"\r\n")
                .getBytes(StandardCharsets.UTF_8));
        baos.write("Content-Type: application/pdf\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        baos.write(pdfBytes);
        baos.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + "/api/batches/upload"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(baos.toByteArray()))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private byte[] createSampleMeeshoPdf(String orderId) throws Exception {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 12);
                cs.setLeading(18f);
                cs.newLineAtOffset(50, 750);
                cs.showText("Meesho Shipping Label");
                cs.newLine();
                cs.showText("Order ID: " + orderId);
                cs.newLine();
                cs.showText("SKU: TEST-SKU-01");
                cs.newLine();
                cs.showText("Qty: 1");
                cs.newLine();
                cs.showText("Courier: Delhivery");
                cs.endText();
            }

            doc.save(baos);
            return baos.toByteArray();
        }
    }

    private String extractStringField(String json, String... fieldNames) {
        for (String field : fieldNames) {
            Matcher m = Pattern.compile("\"" + field + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
            if (m.find()) {
                return m.group(1);
            }
        }
        return null;
    }

    private Long extractLongField(String json, String... fieldNames) {
        for (String field : fieldNames) {
            Matcher m = Pattern.compile("\"" + field + "\"\\s*:\\s*(\\d+)").matcher(json);
            if (m.find()) {
                return Long.parseLong(m.group(1));
            }
        }
        return null;
    }
}