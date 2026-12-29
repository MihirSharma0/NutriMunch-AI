package com.nutrition.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Rejects requests whose declared or streamed body exceeds a configurable limit.
 *
 * <p>Image analysis accepts a base64 data URL inside a JSON body, and a single large
 * upload holds the whole payload in memory. On a small container that is enough for a
 * few concurrent requests to exhaust the heap and restart the process. This filter
 * refuses such requests up front (when {@code Content-Length} is declared) and also
 * bounds chunked streams without a {@code Content-Length} header, returning HTTP 413.
 */
@Component
public class RequestBodySizeLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestBodySizeLimitFilter.class);

    private final long maxBodyBytes;

    /**
     * @param maxBodyBytes maximum accepted body size in bytes
     */
    public RequestBodySizeLimitFilter(@Value("${app.request.max-body-bytes:16777216}") long maxBodyBytes) {
        this.maxBodyBytes = maxBodyBytes;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        long declaredLength = request.getContentLengthLong();
        if (declaredLength > maxBodyBytes) {
            rejectTooLarge(request, response, "declared body of " + declaredLength + " bytes");
            return;
        }
        if (declaredLength < 0) {
            try {
                filterChain.doFilter(new BoundedRequestWrapper(request, maxBodyBytes), response);
            } catch (BodyTooLargeException ex) {
                if (!response.isCommitted()) {
                    rejectTooLarge(request, response, "chunked body");
                }
            }
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void rejectTooLarge(HttpServletRequest request, HttpServletResponse response, String reason)
            throws IOException {
        log.warn("Rejected {} {}: {} exceeds the {} byte limit",
                request.getMethod(), request.getRequestURI(), reason, maxBodyBytes);
        response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"Request body is too large. Maximum allowed size is "
                + maxBodyBytes + " bytes.\"}");
    }

    private static final class BodyTooLargeException extends RuntimeException {
        BodyTooLargeException(long maxBytes) {
            super("Request body exceeded limit of " + maxBytes + " bytes");
        }
    }

    private static final class BoundedRequestWrapper extends HttpServletRequestWrapper {
        private final long maxBytes;

        BoundedRequestWrapper(HttpServletRequest request, long maxBytes) {
            super(request);
            this.maxBytes = maxBytes;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            ServletInputStream delegate = super.getInputStream();
            return new BoundedServletInputStream(delegate, maxBytes);
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String encoding = getCharacterEncoding();
            return new BufferedReader(new InputStreamReader(
                    getInputStream(),
                    encoding != null ? encoding : StandardCharsets.UTF_8.name()));
        }
    }

    private static final class BoundedServletInputStream extends ServletInputStream {
        private final ServletInputStream delegate;
        private final long maxBytes;
        private long bytesRead;

        BoundedServletInputStream(ServletInputStream delegate, long maxBytes) {
            this.delegate = delegate;
            this.maxBytes = maxBytes;
        }

        private void count(long delta) {
            if (delta > 0) {
                bytesRead += delta;
                if (bytesRead > maxBytes) {
                    throw new BodyTooLargeException(maxBytes);
                }
            }
        }

        @Override
        public int read() throws IOException {
            int b = delegate.read();
            if (b != -1) count(1);
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = delegate.read(b, off, len);
            if (n > 0) count(n);
            return n;
        }

        @Override
        public boolean isFinished() {
            return delegate.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegate.isReady();
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            delegate.setReadListener(readListener);
        }
    }
}
