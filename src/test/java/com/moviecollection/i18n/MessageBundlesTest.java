package com.moviecollection.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

import com.moviecollection.config.I18nConfig;

// Plain unit tests of the message files and the MessageSource configuration (no Spring context needed)
class MessageBundlesTest {

    private static final Locale GEORGIAN = Locale.forLanguageTag("ka");

    private final MessageSource messageSource = new I18nConfig().messageSource();

    @Test
    void georgianAndEnglishFilesHaveTheSameKeys() throws IOException {
        Properties georgian = load("messages.properties");
        Properties english = load("messages_en.properties");

        assertThat(english.stringPropertyNames()).containsExactlyInAnyOrderElementsOf(georgian.stringPropertyNames());
    }

    @Test
    void resolvesGeorgianAndEnglish() {
        assertThat(messageSource.getMessage("error.title.404", null, GEORGIAN)).isEqualTo("ვერ მოიძებნა");
        assertThat(messageSource.getMessage("error.title.404", null, Locale.ENGLISH)).isEqualTo("Not Found");
    }

    @Test
    void unsupportedLanguageFallsBackToGeorgianFile() {
        // There is no messages_de.properties: the base file (Georgian) is used, not the server's system language
        assertThat(messageSource.getMessage("status.running", null, Locale.GERMAN))
                .isEqualTo("Movie Collection Manager სერვისი მუშაობს");
    }

    @Test
    void placeholdersAreFilledInEveryLanguage() throws IOException {
        // Catches a single apostrophe in a message with {0}, which would make MessageFormat swallow the value
        for (String key : load("messages.properties").stringPropertyNames()) {
            if (!messageSource.getMessage(key, null, GEORGIAN).contains("{0}")) {
                continue;
            }
            Object[] args = {"VALUE0", "VALUE1"};
            assertThat(messageSource.getMessage(key, args, GEORGIAN)).as("ka: " + key).contains("VALUE0");
            assertThat(messageSource.getMessage(key, args, Locale.ENGLISH)).as("en: " + key).contains("VALUE0");
        }
        assertThat(messageSource.getMessage("error.username.taken", new Object[] {"bob"}, Locale.ENGLISH))
                .isEqualTo("Username 'bob' is already taken");
    }

    private static Properties load(String fileName) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = MessageBundlesTest.class.getClassLoader().getResourceAsStream(fileName)) {
            assertThat(input).as(fileName).isNotNull();
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
