package com.example.playon.coach.gemini;

import java.util.List;

/** Bagian jawaban generateContent yang dipakai app. */
public class GeminiResponse {

    public List<Candidate> candidates;

    public static class Candidate {
        public Content content;
        public String finishReason;
    }

    public static class Content {
        public List<Part> parts;
    }

    public static class Part {
        public String text;
        /** true untuk ringkasan proses berpikir model; tidak ditampilkan. */
        public Boolean thought;
    }

    /** Gabungan teks kandidat pertama, null kalau kosong (misalnya diblokir filter). */
    public String text() {
        if (candidates == null || candidates.isEmpty() || candidates.get(0) == null
                || candidates.get(0).content == null || candidates.get(0).content.parts == null) {
            return null;
        }
        StringBuilder b = new StringBuilder();
        for (Part p : candidates.get(0).content.parts) {
            if (p != null && p.text != null && !Boolean.TRUE.equals(p.thought)) {
                b.append(p.text);
            }
        }
        String s = b.toString().trim();
        return s.isEmpty() ? null : s;
    }
}
