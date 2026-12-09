package com.example.playon.coach.gemini;

import java.util.Collections;
import java.util.List;

/** Body generateContent. Field null tidak ikut dikirim (Gson). */
public class GeminiRequest {

    public Content systemInstruction;
    public List<Content> contents;
    public GenerationConfig generationConfig;

    public static class Content {
        public String role;
        public List<Part> parts;

        static Content of(String role, String text) {
            Content c = new Content();
            c.role = role;
            Part p = new Part();
            p.text = text;
            c.parts = Collections.singletonList(p);
            return c;
        }
    }

    public static class Part {
        public String text;
    }

    public static class GenerationConfig {
        public Double temperature;
        public Integer maxOutputTokens;
        /** "application/json" untuk AI search. */
        public String responseMimeType;
        public ThinkingConfig thinkingConfig;
    }

    public static class ThinkingConfig {
        /** Model Gemini 3: "minimal" supaya jawaban cepat dan token tidak habis untuk berpikir. */
        public String thinkingLevel;
    }

    static GeminiRequest of(String system, String prompt, boolean json, boolean minimalThinking) {
        GeminiRequest r = new GeminiRequest();
        r.systemInstruction = Content.of(null, system);
        r.contents = Collections.singletonList(Content.of("user", prompt));
        GenerationConfig g = new GenerationConfig();
        g.temperature = json ? 0.1 : 0.7;
        g.maxOutputTokens = 512;
        if (json) {
            g.responseMimeType = "application/json";
        }
        if (minimalThinking) {
            g.thinkingConfig = new ThinkingConfig();
            g.thinkingConfig.thinkingLevel = "minimal";
        }
        r.generationConfig = g;
        return r;
    }
}
