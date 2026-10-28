package com.example.memoryassistant.security;

import com.example.memoryassistant.service.PetClaimService.DownloadDetails;
import com.example.memoryassistant.service.SiteAnalyticsService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Count bytes accepted by the servlet transport, not tickets or file reads. */
@Component @Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE + 20)
public class DownloadMetricsFilter extends OncePerRequestFilter {
    public static final String OBSERVATION = DownloadMetricsFilter.class.getName() + ".validated";
    private final SiteAnalyticsService analytics;
    public DownloadMetricsFilter(SiteAnalyticsService analytics) { this.analytics = analytics; }
    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        return !analytics.enabled() || !"GET".equals(request.getMethod()) || !"/api/pets/download".equals(request.getRequestURI());
    }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws IOException, ServletException {
        CountingResponse wrapped = new CountingResponse(response);
        boolean returned = false;
        try { chain.doFilter(request, wrapped); wrapped.flushBuffer(); returned = true; }
        finally {
            var details = request.getAttribute(OBSERVATION) instanceof DownloadDetails d ? d : null;
            String outcome = "DOWNLOAD_FAILED";
            if (returned && details != null && wrapped.getStatus() == 206) outcome = "DOWNLOAD_PARTIAL";
            else if (returned && details != null && wrapped.getStatus() == 200 && wrapped.expected > 0 && wrapped.bytes == wrapped.expected)
                outcome = "DOWNLOAD_FULL";
            analytics.download(outcome, details == null ? "unknown" : details.channel(), details == null ? null : details.ticketFingerprint());
        }
    }
    static class CountingResponse extends HttpServletResponseWrapper {
        long bytes, expected = -1;
        private ServletOutputStream output;
        CountingResponse(HttpServletResponse response) { super(response); }
        @Override public void setContentLengthLong(long length) { expected = length; super.setContentLengthLong(length); }
        @Override public void setContentLength(int length) { expected = length; super.setContentLength(length); }
        @Override public void setHeader(String name, String value) {
            if ("Content-Length".equalsIgnoreCase(name)) expected = Long.parseLong(value);
            super.setHeader(name, value);
        }
        @Override public void addHeader(String name, String value) {
            if ("Content-Length".equalsIgnoreCase(name)) expected = Long.parseLong(value);
            super.addHeader(name, value);
        }
        @Override public ServletOutputStream getOutputStream() throws IOException {
            if (output == null) {
                var delegate = super.getOutputStream();
                output = new ServletOutputStream() {
                    @Override public boolean isReady() { return delegate.isReady(); }
                    @Override public void setWriteListener(WriteListener listener) { delegate.setWriteListener(listener); }
                    @Override public void write(int value) throws IOException { delegate.write(value); bytes++; }
                    @Override public void write(byte[] data, int offset, int length) throws IOException { delegate.write(data, offset, length); bytes += length; }
                    @Override public void flush() throws IOException { delegate.flush(); }
                    @Override public void close() throws IOException { delegate.close(); }
                };
            }
            return output;
        }
    }
}
