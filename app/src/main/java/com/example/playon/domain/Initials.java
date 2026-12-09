package com.example.playon.domain;

import java.util.Locale;

/** Inisial nama untuk avatar tanpa foto. */
public final class Initials {

    private Initials() {
    }

    /** "Budi Santoso" → "BS", "budi" → "B", kosong → "?". */
    public static String of(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "?";
        }
        String[] words = name.trim().split("\\s+");
        String first = firstChar(words[0]);
        if (words.length == 1) {
            return first.toUpperCase(Locale.ROOT);
        }
        return (first + firstChar(words[words.length - 1])).toUpperCase(Locale.ROOT);
    }

    private static String firstChar(String word) {
        return word.substring(0, Character.charCount(word.codePointAt(0)));
    }
}
