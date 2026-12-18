package net.chaimae.creditservice.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Protects /api/internal/** endpoints (used by the Telegram bot) with a shared API key header.
 */
@Component
public class BotApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Bot-Api-Key";

    private final byte[] expectedKey;

    public BotApiKeyFilter(@Value("${ebank.bot.api-key:ebank-bot-secret}") String botApiKey) {
        this.expectedKey = botApiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (request.getRequestURI().startsWith("/api/internal/")) {
            String providedKey = request.getHeader(HEADER);
            if (providedKey == null || !MessageDigest.isEqual(
                    providedKey.getBytes(StandardCharsets.UTF_8), expectedKey)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Clé API bot invalide ou absente.\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
