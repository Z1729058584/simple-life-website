package com.example.memoryassistant.service;

import com.example.memoryassistant.model.PetHomeDocument;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MemoryKeywordScreeningTest {
    @Test void customTermsSplitOnNewlinesNotLatinLetters() {
        var custom = new MemoryKeywordScreening("winter\r\nrunner\nnormal");
        assertTrue(custom.matches("winter"));
        assertTrue(custom.matches("runner"));
        assertTrue(custom.matches("normal"));
        assertFalse(custom.matches("win"));
        assertFalse(custom.matches("te"));
    }
    final MemoryKeywordScreening screening = new MemoryKeywordScreening("合成限制词,TESTWORD");
    PetHomeDocument home(String title, String text) {
        return new PetHomeDocument("pet", "", "", false,
            List.of(new PetHomeDocument.Entry("one", title, text, "", false)));
    }
    @Test void normalPrivateTextNeedsNoReview() {
        assertDoesNotThrow(() -> screening.checkChanges(null, home("午后", "今天和猫咪晒太阳")));
    }
    @Test void titlesAndBodiesAreScreenedIndependently() {
        assertThrows(IllegalArgumentException.class, () -> screening.checkChanges(null, home("合成限制词", "正常")));
        assertThrows(IllegalArgumentException.class, () -> screening.checkChanges(null, home("正常", "合成限制词")));
        assertDoesNotThrow(() -> screening.checkChanges(null, home("合成", "限制词")));
    }
    @Test void checksUnicodeWidthCaseWhitespaceAndInvisibleCharacters() {
        assertTrue(screening.matches("ｔＥＳＴＷＯＲＤ"));
        assertTrue(screening.matches("合 成\u200b限\u2060制\t词"));
        assertFalse(screening.matches("这是一个普通词"));
    }
    @Test void unchangedLegacyDraftIsNotBlockedButEditsAreCheckedAgain() {
        var previous = home("旧稿", "合成限制词");
        assertDoesNotThrow(() -> screening.checkChanges(previous, previous));
        assertThrows(IllegalArgumentException.class, () -> screening.checkChanges(previous, home("新标题", "合成限制词")));
        assertDoesNotThrow(() -> screening.checkChanges(previous, PetHomeDocument.empty()));
        assertDoesNotThrow(() -> screening.checkChanges(previous, home("修改后", "正常")));
    }
    @Test void emptyDictionaryFailsAtStartupInsteadOfSilentlyDisabling() {
        assertThrows(IllegalArgumentException.class, () -> new MemoryKeywordScreening(" ,\n， "));
    }
    @Test void errorDoesNotEchoPrivateContentOrDictionary() {
        var error = assertThrows(IllegalArgumentException.class,
            () -> screening.checkChanges(null, home("私密标题", "合成限制词和私密正文")));
        assertFalse(error.getMessage().contains("合成限制词"));
        assertFalse(error.getMessage().contains("私密标题"));
    }
}
