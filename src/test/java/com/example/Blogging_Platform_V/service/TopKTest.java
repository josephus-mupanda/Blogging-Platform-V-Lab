package com.example.Blogging_Platform_V.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Lab 5: the heap (topK) must give the same best values as sorting everything. */
class TopKTest {

    @Test
    void givesTheSameValuesAsSortingEverything() {
        Random random = new Random(42);
        Map<Long, Long> counts = new HashMap<>();
        for (long post = 1; post <= 5_000; post++) {
            counts.put(post, (long) random.nextInt(1_000));
        }

        List<Long> fromHeap = AnalyticsService.topK(counts, 10).stream().map(Map.Entry::getValue).toList();

        List<Long> fromSort = new ArrayList<>(counts.values());
        fromSort.sort(java.util.Comparator.reverseOrder());

        assertThat(fromHeap).isEqualTo(fromSort.subList(0, 10));
    }

    @Test
    void worksWhenThereAreFewerPostsThanK() {
        Map<Long, Long> counts = Map.of(1L, 5L, 2L, 9L);

        assertThat(AnalyticsService.topK(counts, 10)).extracting(Map.Entry::getKey).containsExactly(2L, 1L);
    }

    @Test
    void emptyInputGivesAnEmptyList() {
        assertThat(AnalyticsService.topK(Map.of(), 10)).isEmpty();
    }
}
