package com.unifile.core.service;

import com.unifile.core.client.MlWorkerClient;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.dto.SearchDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.SearchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchService {

    private final SearchRepository searchRepository;
    private final MlWorkerClient mlWorkerClient;

    @Transactional(readOnly = true)
    public SearchDtos.SearchResponse search(
        Long userId,
        String query,
        String mode,
        ProviderType provider,
        Long connectionId,
        String types,
        int limit
    ) {
        if (!StringUtils.hasText(query)) {
            throw UnifileException.validationError("Từ khóa tìm kiếm (q) không được để trống");
        }

        String effectiveMode = StringUtils.hasText(mode) ? mode.trim().toLowerCase() : "keyword";
        int boundedLimit = Math.max(1, Math.min(limit, 100));
        List<SearchRepository.RawSearchRow> rows;

        if ("keyword".equals(effectiveMode)) {
            rows = searchRepository.searchKeyword(
                userId, query.trim(), provider, connectionId, types, boundedLimit
            );
        } else if ("semantic".equals(effectiveMode)) {
            MlWorkerClient.EmbeddingResult queryEmbedding = mlWorkerClient.embedText(query.trim());
            rows = searchRepository.searchSemantic(
                userId, queryEmbedding.vector(), queryEmbedding.modelVersion(),
                provider, connectionId, types, boundedLimit
            );
        } else {
            throw UnifileException.validationError("Chế độ tìm kiếm không hợp lệ: " + effectiveMode);
        }

        List<SearchDtos.SearchResultItem> items = rows.stream()
            .map(row -> SearchDtos.SearchResultItem.builder()
                .fileId(row.fileId())
                .connectionId(row.connectionId())
                .providerType(row.providerType())
                .providerName(row.providerName())
                .name(row.name())
                .mimeType(row.mimeType())
                .sizeBytes(row.sizeBytes())
                .pathOrUrl(row.pathOrUrl())
                .modifiedAt(row.modifiedAt())
                .isDirectory(row.isDirectory())
                .score(Math.round(row.score() * 1000.0) / 1000.0)
                .snippet(buildSnippet(row.extractedText(), query.trim()))
                .build())
            .toList();

        return SearchDtos.SearchResponse.builder()
            .query(query.trim())
            .mode(effectiveMode)
            .total(items.size())
            .results(items)
            .build();
    }

    String buildSnippet(String text, String query) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        String lowerText = text.toLowerCase();
        String lowerQuery = query.toLowerCase();
        int idx = lowerText.indexOf(lowerQuery);
        if (idx < 0) {
            return text.length() <= 160 ? text : text.substring(0, 160) + "...";
        }
        int start = Math.max(0, idx - 60);
        int end = Math.min(text.length(), idx + query.length() + 100);
        String slice = text.substring(start, end).replaceAll("\\s+", " ").trim();
        return (start > 0 ? "..." : "") + slice + (end < text.length() ? "..." : "");
    }
}
