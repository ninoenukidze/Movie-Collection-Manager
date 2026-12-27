package com.moviecollection.i18n;

import java.util.List;
import java.util.Locale;

import org.springframework.util.StringUtils;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Decides which language a response is written in:
 * <ol>
 *   <li>the {@code ?lang=} query parameter, if it names a supported language (handy in a browser or Swagger UI);</li>
 *   <li>otherwise the {@code Accept-Language} header, matched against the supported languages
 *       (e.g. {@code en-US,en;q=0.9} -> English);</li>
 *   <li>otherwise - no header, or only unsupported languages such as {@code fr} - the default language, Georgian.</li>
 * </ol>
 */
public class ApiLocaleResolver extends AcceptHeaderLocaleResolver {

    public static final String LANG_PARAMETER = "lang";

    public ApiLocaleResolver(Locale defaultLocale, List<Locale> supportedLocales) {
        setDefaultLocale(defaultLocale);
        setSupportedLocales(supportedLocales);
    }

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        String lang = request.getParameter(LANG_PARAMETER);
        if (StringUtils.hasText(lang)) {
            String language = Locale.forLanguageTag(lang.trim()).getLanguage();
            for (Locale supported : getSupportedLocales()) {
                if (supported.getLanguage().equals(language)) {
                    return supported;
                }
            }
        }
        return super.resolveLocale(request);
    }
}
