package com.example.memoryassistant.security;

import com.example.memoryassistant.service.PetClaimService.DownloadDetails;
import com.example.memoryassistant.service.SiteAnalyticsService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DownloadMetricsFilterTest {
    private final SiteAnalyticsService analytics = mock(SiteAnalyticsService.class);
    @Test void abortedAndShortWritesNeverCountAsCompleted() throws Exception {
        when(analytics.enabled()).thenReturn(true);
        var filter = new DownloadMetricsFilter(analytics);
        var request = new MockHttpServletRequest("GET", "/api/pets/download");
        request.setAttribute(DownloadMetricsFilter.OBSERVATION, new DownloadDetails(Path.of("fixture.zip"), "website", "fingerprint"));
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
            res.setContentLength(100); res.getOutputStream().write(new byte[50]);
        });
        verify(analytics).download("DOWNLOAD_FAILED", "website", "fingerprint");
        reset(analytics); when(analytics.enabled()).thenReturn(true);
        var broken = new MockHttpServletResponse() {
            @Override public ServletOutputStream getOutputStream() {
                return new ServletOutputStream() {
                    public boolean isReady() { return true; }
                    public void setWriteListener(WriteListener l) {}
                    public void write(int b) throws IOException { throw new IOException("isolated client abort"); }
                };
            }
        };
        assertThrows(IOException.class, () -> filter.doFilter(request, broken, (req, res) -> {
            res.setContentLength(1); res.getOutputStream().write(1);
        }));
        verify(analytics).download("DOWNLOAD_FAILED", "website", "fingerprint");
    }
    @Test void disabledCollectorHealthAndHeadAreNotDownloadRequests() throws Exception {
        var filter = new DownloadMetricsFilter(analytics);
        filter.doFilter(new MockHttpServletRequest("GET", "/api/pets/download"), new MockHttpServletResponse(), (req, res) -> {});
        when(analytics.enabled()).thenReturn(true);
        filter.doFilter(new MockHttpServletRequest("HEAD", "/api/pets/download"), new MockHttpServletResponse(), (req, res) -> {});
        filter.doFilter(new MockHttpServletRequest("GET", "/api/health"), new MockHttpServletResponse(), (req, res) -> {});
        verify(analytics, never()).download(any(), any(), any());
    }
}
