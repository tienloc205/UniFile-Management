package com.unifile.core.service;

import com.unifile.core.client.MlWorkerClient;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.dto.SearchDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.SearchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    @Mock
    private SearchRepository searchRepository;
    @Mock
    private MlWorkerClient mlWorkerClient;

    private SearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new SearchService(searchRepository, mlWorkerClient);
    }

    @Test
    void keywordSearchReturnsResultsWithSnippetAndFilters() {
        SearchRepository.RawSearchRow row = new SearchRepository.RawSearchRow(
            42L,
            2L,
            ProviderType.GOOGLE_DRIVE,
            "Google Drive",
            "hop-dong.pdf",
            "application/pdf",
            1024L,
            "https://drive.google.com/file/d/abc",
            OffsetDateTime.now(),
            false,
            1.45,
            "Day la noi dung hop dong thue nha nam 2026 giua hai ben."
        );

        when(searchRepository.searchKeyword(1L, "hop dong", ProviderType.GOOGLE_DRIVE, null, "pdf", 10))
            .thenReturn(List.of(row));

        SearchDtos.SearchResponse resp = searchService.search(
            1L, "hop dong", "keyword", ProviderType.GOOGLE_DRIVE, null, "pdf", 10
        );

        assertEquals(1, resp.getTotal());
        assertEquals(42L, resp.getResults().get(0).getFileId());
        assertEquals(ProviderType.GOOGLE_DRIVE, resp.getResults().get(0).getProviderType());
        assertTrue(resp.getResults().get(0).getSnippet().contains("hop dong"));
        verify(searchRepository).searchKeyword(1L, "hop dong", ProviderType.GOOGLE_DRIVE, null, "pdf", 10);
    }

    @Test
    void semanticSearchCallsMlWorkerAndPgVector() {
        float[] vec = new float[512];
        vec[0] = 0.25f;
        when(mlWorkerClient.embedText("mon pho"))
            .thenReturn(new MlWorkerClient.EmbeddingResult(vec, "clip-ViT-B-32", 512));

        SearchRepository.RawSearchRow row = new SearchRepository.RawSearchRow(
            7L, 1L, ProviderType.LOCAL, "Anh", "pho-bo.jpg", "image/jpeg",
            2048L, "D:/Anh/pho-bo.jpg", OffsetDateTime.now(), false, 0.8912, null
        );
        when(searchRepository.searchSemantic(1L, vec, "clip-ViT-B-32", null, null, null, 5))
            .thenReturn(List.of(row));

        SearchDtos.SearchResponse resp = searchService.search(
            1L, "mon pho", "semantic", null, null, null, 5
        );

        assertEquals("semantic", resp.getMode());
        assertEquals(1, resp.getTotal());
        assertEquals("pho-bo.jpg", resp.getResults().get(0).getName());
        assertEquals(0.891, resp.getResults().get(0).getScore());
    }

    @Test
    void rejectsEmptyQueryAndPropagatesMlWorkerOutage() {
        assertThrows(UnifileException.class, () ->
            searchService.search(1L, "   ", "keyword", null, null, null, 10)
        );
        when(mlWorkerClient.embedText("mon pho"))
            .thenThrow(UnifileException.providerUnavailable("ML Worker offline"));
        UnifileException ex = assertThrows(UnifileException.class, () ->
            searchService.search(1L, "mon pho", "semantic", null, null, null, 10)
        );
        assertEquals("PROVIDER_UNAVAILABLE", ex.getErrorCode());
    }
}
