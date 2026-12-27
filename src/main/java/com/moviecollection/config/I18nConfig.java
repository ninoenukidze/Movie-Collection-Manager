package com.moviecollection.config;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;

import com.moviecollection.i18n.ApiLocaleResolver;

/**
 * Localization (i18n) setup.
 * <ul>
 *   <li><b>MessageSource</b> - texts live in {@code messages.properties} (Georgian, the primary language and the
 *       final fallback) and {@code messages_en.properties} (English). A key missing from the English file falls
 *       back to the Georgian text.</li>
 *   <li><b>LocaleResolver</b> - picks the language per request: {@code ?lang=}, then {@code Accept-Language},
 *       then the default (Georgian).</li>
 *   <li><b>Validator</b> - Bean Validation reads its messages ({@code message = "{validation...}"}) from the same
 *       MessageSource, so validation errors are translated too.</li>
 * </ul>
 */
@Configuration
public class I18nConfig {

    // The bean must be called "messageSource" for Spring to use it
    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        messageSource.setBasenames("messages");
        messageSource.setDefaultEncoding("UTF-8");
        // Fall back to messages.properties (Georgian), not to the server's operating-system language
        messageSource.setFallbackToSystemLocale(false);
        return messageSource;
    }

    // The bean must be called "localeResolver" for Spring MVC to use it
    @Bean
    public LocaleResolver localeResolver(@Value("${app.i18n.default-locale:ka}") String defaultLocale,
                                         @Value("${app.i18n.supported-locales:ka,en}") String[] supportedLocales) {
        List<Locale> supported = Arrays.stream(supportedLocales)
                .map(String::trim)
                .map(Locale::forLanguageTag)
                .toList();
        return new ApiLocaleResolver(Locale.forLanguageTag(defaultLocale.trim()), supported);
    }

    // Validation messages such as "{validation.movie.title.required}" are looked up in messages*.properties
    @Bean
    public LocalValidatorFactoryBean validator(MessageSource messageSource) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }
}
