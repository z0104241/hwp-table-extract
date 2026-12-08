package kr.tableextract.excel;

import kr.tableextract.model.Table;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Excel 시트명 규칙: 31자 이하, 금지문자 제거, 중복 방지. */
public class SheetNamer {
    private final Set<String> used = new HashSet<>();

    public String nameFor(Table t) {
        String base = t.title.isBlank() ? "표" + t.index : t.index + "_" + t.title;
        String suffix = t.nestedIndex > 0 ? "-내부" + t.nestedIndex : "";
        base = sanitize(base);
        int max = 31 - suffix.length();
        if (base.length() > max) base = base.substring(0, max);
        return unique(base + suffix);
    }

    private String unique(String name) {
        String n = name;
        int k = 2;
        while (!used.add(n.toLowerCase(Locale.ROOT))) {
            String suf = "_" + k++;
            n = name.substring(0, Math.min(name.length(), 31 - suf.length())) + suf;
        }
        return n;
    }

    static String sanitize(String s) {
        s = s.replaceAll("[:\\\\/?*\\[\\]]", " ").replaceAll("\\s+", " ").trim();
        while (s.startsWith("'")) s = s.substring(1);
        while (s.endsWith("'")) s = s.substring(0, s.length() - 1);
        return s.isEmpty() ? "표" : s;
    }
}
