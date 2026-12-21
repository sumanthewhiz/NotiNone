package app.notinone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

final class Rules {
    enum Decision {
        DISALLOWED, NOT_ON_ALLOW_LIST, ALLOWED, NO_BLOCK, UNREADABLE;

        boolean dismiss() {
            return this == DISALLOWED || this == NOT_ON_ALLOW_LIST;
        }
    }

    static final Rules EMPTY = new Rules("", "");

    final List<String> allow;
    final List<String> disallow;
    private final List<String> keep;
    private final List<String> hide;

    Rules(String allowed, String disallowed) {
        allow = keywords(allowed);
        disallow = keywords(disallowed);
        keep = folded(allow);
        hide = folded(disallow);
    }

    static List<String> keywords(String input) {
        List<String> words = new ArrayList<>();
        Set<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String part : input.split("[,\\r\\n]+")) {
            String word = part.trim();
            if (!word.isEmpty() && seen.add(word)) words.add(word);
        }
        return Collections.unmodifiableList(words);
    }

    private static List<String> folded(List<String> words) {
        List<String> result = new ArrayList<>(words.size());
        for (String word : words) result.add(word.toLowerCase(Locale.ROOT));
        return result;
    }

    boolean isEmpty() {
        return allow.isEmpty() && disallow.isEmpty();
    }

    Decision decide(Iterable<? extends CharSequence> parts) {
        boolean readable = false;
        boolean allowed = false;
        for (CharSequence part : parts) {
            if (part == null || part.length() == 0) continue;
            String text = part.toString().trim().toLowerCase(Locale.ROOT);
            if (text.isEmpty()) continue;
            readable = true;
            for (String word : hide) {
                if (text.contains(word)) return Decision.DISALLOWED;
            }
            if (!allowed) {
                for (String word : keep) {
                    if (text.contains(word)) {
                        if (hide.isEmpty()) return Decision.ALLOWED;
                        allowed = true;
                        break;
                    }
                }
            }
        }
        if (!readable) return Decision.UNREADABLE;
        if (keep.isEmpty()) return Decision.NO_BLOCK;
        return allowed ? Decision.ALLOWED : Decision.NOT_ON_ALLOW_LIST;
    }
}
