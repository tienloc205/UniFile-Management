package com.unifile.core.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.unifile.core.constant.MlConstants;
import com.unifile.core.exception.UnifileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * HTTP client gọi sang Python FastAPI ML Worker (/internal/v1/embeddings/...).
 */
@Component
@Slf4j
public class MlWorkerClient {

    private final RestClient restClient;
    private final int maxImageSizeMb;

    public record EmbeddingResult(float[] vector, String modelVersion, int dimension) {}

    private record MlEmbeddingResponse(
        List<Double> embedding,
        @JsonProperty("model_version") String modelVersion,
        int dimension
    ) {}

    public MlWorkerClient(
        @Value("${ml.worker.base-url:http://localhost:8000}") String baseUrl,
        @Value("${ml.worker.timeout-seconds:30}") int timeoutSeconds,
        @Value("${ml.worker.max-image-size-mb:10}") int maxImageSizeMb
    ) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(Math.max(5, timeoutSeconds)));

        this.restClient = RestClient.builder()
            .baseUrl(baseUrl.replaceAll("/+$", ""))
            .requestFactory(factory)
            .build();
        this.maxImageSizeMb = maxImageSizeMb;
    }

    public EmbeddingResult embedText(String text) {
        if (!StringUtils.hasText(text)) {
            throw UnifileException.validationError("Nội dung truy vấn embedding không được để trống");
        }
        try {
            MlEmbeddingResponse resp = restClient.post()
                .uri("/internal/v1/embeddings/text")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", text))
                .retrieve()
                .body(MlEmbeddingResponse.class);
            return validateAndConvert(resp);
        } catch (UnifileException e) {
            throw e;
        } catch (Exception e) {
            log.error("Lỗi khi gọi ML Worker /embeddings/text: {}", e.getMessage());
            throw UnifileException.providerUnavailable("ML Worker không khả dụng hoặc quá thời gian chờ: " + e.getMessage());
        }
    }

    public EmbeddingResult embedImage(byte[] imageBytes, String filename, String contentType) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw UnifileException.validationError("Dữ liệu ảnh trống");
        }
        long maxBytes = (long) maxImageSizeMb * 1024 * 1024;
        if (imageBytes.length > maxBytes) {
            throw UnifileException.validationError("Ảnh vượt quá kích thước tối đa " + maxImageSizeMb + "MB");
        }

        String safeName = StringUtils.hasText(filename) ? filename : "image.jpg";
        String effectiveMime = (StringUtils.hasText(contentType) && contentType.startsWith("image/"))
            ? contentType
            : (safeName.toLowerCase().endsWith(".png") ? "image/png" : "image/jpeg");

        ByteArrayResource filePart = new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return safeName;
            }
        };

        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(effectiveMime));
        HttpEntity<ByteArrayResource> fileEntity = new HttpEntity<>(filePart, partHeaders);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", fileEntity);

        try {
            MlEmbeddingResponse resp = restClient.post()
                .uri("/internal/v1/embeddings/image")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(MlEmbeddingResponse.class);
            return validateAndConvert(resp);
        } catch (UnifileException e) {
            throw e;
        } catch (Exception e) {
            log.error("Lỗi khi gọi ML Worker /embeddings/image cho {}: {}", safeName, e.getMessage());
            throw UnifileException.providerUnavailable("ML Worker không khả dụng hoặc quá thời gian chờ: " + e.getMessage());
        }
    }

    private EmbeddingResult validateAndConvert(MlEmbeddingResponse resp) {
        if (resp == null || resp.embedding() == null || resp.embedding().isEmpty()) {
            throw UnifileException.providerUnavailable("ML Worker trả về vector rỗng");
        }
        if (resp.dimension() != MlConstants.EXPECTED_EMBEDDING_DIMENSION
                || resp.embedding().size() != MlConstants.EXPECTED_EMBEDDING_DIMENSION) {
            throw UnifileException.providerUnavailable(
                "Sai kích thước vector embedding: kỳ vọng "
                    + MlConstants.EXPECTED_EMBEDDING_DIMENSION + ", nhận " + resp.embedding().size()
            );
        }
        float[] vector = new float[resp.embedding().size()];
        for (int i = 0; i < resp.embedding().size(); i++) {
            vector[i] = resp.embedding().get(i).floatValue();
        }
        return new EmbeddingResult(vector, resp.modelVersion(), resp.dimension());
    }
}
