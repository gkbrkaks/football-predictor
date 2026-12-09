package com.ninetyduel.i18n;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Translates the server's user-facing texts (errors, notifications) into the app languages.
 *
 * <p>The texts are written in Turkish in the code. {@code i18n/server-messages.json} lists each of them
 * ("key", with {0}, {1}... for the variable parts) and its translations. A text without an entry, or a
 * language without a translation, is returned unchanged.
 */
public final class ServerMessages {

    private record Entry(Pattern pattern, Map<String, String> translations) {
    }

    private static final Map<String, Map<String, String>> EXACT = new HashMap<>();
    private static final List<Entry> TEMPLATES = new ArrayList<>();
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d)}");

    static {
        try (InputStream in = new ClassPathResource("i18n/server-messages.json").getInputStream()) {
            List<Map<String, String>> rows = new ObjectMapper().readValue(in, new TypeReference<>() {
            });
            for (Map<String, String> row : rows) {
                Map<String, String> translations = new HashMap<>(row);
                String key = translations.remove("key");
                if (!PLACEHOLDER.matcher(key).find()) {
                    EXACT.put(key, translations);
                    continue;
                }
                StringBuilder regex = new StringBuilder("^");
                Matcher m = PLACEHOLDER.matcher(key);
                int last = 0;
                while (m.find()) {
                    regex.append(Pattern.quote(key.substring(last, m.start())))
                            .append("(?<g").append(m.group(1)).append(">.*?)");
                    last = m.end();
                }
                regex.append(Pattern.quote(key.substring(last))).append('$');
                TEMPLATES.add(new Entry(Pattern.compile(regex.toString(), Pattern.DOTALL), translations));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("i18n/server-messages.json could not be read", e);
        }
    }

    private ServerMessages() {
    }

    /** {@code text} in {@code language}; unchanged when the language is unknown or there is no translation. */
    public static String translate(String language, String text) {
        String lang = Languages.normalize(language);
        if (lang == null || text == null) {
            return text;
        }
        Map<String, String> exact = EXACT.get(text);
        if (exact != null) {
            return exact.getOrDefault(lang, text);
        }
        for (Entry entry : TEMPLATES) {
            Matcher m = entry.pattern().matcher(text);
            if (!m.matches()) {
                continue;
            }
            String target = entry.translations().get(lang);
            if (target == null) {
                return text;
            }
            Matcher p = PLACEHOLDER.matcher(target);
            StringBuilder out = new StringBuilder();
            while (p.find()) {
                String value = m.group("g" + p.group(1));
                // a variable part can itself be a known word, e.g. "özel" -> "private"
                Map<String, String> word = EXACT.get(value);
                if (word != null) {
                    value = word.getOrDefault(lang, value);
                }
                p.appendReplacement(out, Matcher.quoteReplacement(value));
            }
            p.appendTail(out);
            return out.toString();
        }
        return text;
    }

    /** {@code text} in the language of the current HTTP request. */
    public static String forRequest(String text) {
        return translate(Languages.currentRequest(), text);
    }
}
