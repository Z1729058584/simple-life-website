package com.example.memoryassistant.service;

import com.example.memoryassistant.model.PetHomeDocument;
import java.text.Normalizer;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Local text-only screening, not an assertion that content is safe to publish. */
@Service
public class MemoryKeywordScreening {
    private final List<String> terms;
    public MemoryKeywordScreening(@Value("${app.memory-screening.blocked-terms:}") String configured) {
        terms = Arrays.stream(configured.split("[,，\\r\\n]"))
            .map(MemoryKeywordScreening::normalize).filter(s -> !s.isEmpty()).distinct().toList();
        if (terms.isEmpty()) throw new IllegalArgumentException("回忆自动检查词库不能为空");
    }
    private static String normalize(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder();
        Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).codePoints()
            .filter(c -> !Character.isWhitespace(c) && !Character.isSpaceChar(c)
                && Character.getType(c) != Character.FORMAT)
            .forEach(out::appendCodePoint);
        return out.toString();
    }
    public boolean matches(String value) {
        String normalized = normalize(value);
        return terms.stream().anyMatch(normalized::contains);
    }
    /** Check only new/changed entries so legacy drafts can still be removed or left untouched. */
    public void checkChanges(PetHomeDocument previous, PetHomeDocument next) {
        Map<String, PetHomeDocument.Entry> old = new HashMap<>();
        if (previous != null) previous.entries().forEach(e -> old.put(e.id(), e));
        for (var entry : next.entries()) {
            if (Objects.equals(old.get(entry.id()), entry)) continue;
            if (matches(entry.title()) || matches(entry.text()))
                throw new IllegalArgumentException("这条回忆的标题或正文命中了内容限制词，请修改后再保存；原有回忆未被更改");
        }
    }
}
