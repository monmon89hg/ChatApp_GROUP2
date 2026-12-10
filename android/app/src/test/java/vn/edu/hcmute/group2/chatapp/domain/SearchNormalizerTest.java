package vn.edu.hcmute.group2.chatapp.domain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SearchNormalizerTest {

    @Test
    public void normalizesVietnameseDiacriticsCaseAndSpaces() {
        assertEquals("nguyen quoc an", SearchNormalizer.normalize("  Nguyễn   Quốc   An "));
        assertEquals("dong do", SearchNormalizer.normalize("Đông Đô"));
        assertEquals("mai hop nhom nhe", SearchNormalizer.normalize("Mai họp\tnhóm\nnhé"));
    }

    @Test
    public void matchesVietnameseWithOrWithoutAccents() {
        assertTrue(SearchNormalizer.matches("Nguyễn Quốc An", "quoc an"));
        assertTrue(SearchNormalizer.matches("Đi ăn trưa không?", "di an"));
        assertTrue(SearchNormalizer.matches("Họp đồ án nhóm 2", "DO AN"));
        assertFalse(SearchNormalizer.matches("Họp đồ án nhóm 2", "bài tập"));
    }

    @Test
    public void findsOriginalHighlightRangeAcrossDiacritics() {
        String text = "Mai họp đồ án nhóm 2 nhé";
        int[] range = SearchNormalizer.findMatchRange(text, "do an");
        assertNotNull(range);
        assertArrayEquals(new int[] {8, 13}, range);
        assertEquals("đồ án", text.substring(range[0], range[1]));
        assertNull(SearchNormalizer.findMatchRange(text, "không khớp"));
    }
}
