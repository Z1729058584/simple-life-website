package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.*;
import com.example.memoryassistant.model.PetHomeDocument;
import com.example.memoryassistant.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MemoryReviewServiceTest {
    final MemoryReviewRepository reviews = mock(MemoryReviewRepository.class);
    final MemoryReviewAuditRepository audit = mock(MemoryReviewAuditRepository.class);
    final PetHomeRepository homes = mock(PetHomeRepository.class);
    final AdminAccess admins = mock(AdminAccess.class);
    final ObjectMapper json = new ObjectMapper();
    MemoryReviewService service(boolean enabled) {
        var s = new MemoryReviewService(reviews,audit,homes,json,admins,enabled);
        ReflectionTestUtils.setField(s,"manager",mock(jakarta.persistence.EntityManager.class)); return s;
    }
    MemoryReviewEntity review() {
        var r=new MemoryReviewEntity(); r.setUserId("owner"); r.setEntryId("one"); r.setContentHash("synthetic");
        r.setSnapshot("synthetic submitted snapshot"); r.setVersion(0L); return r;
    }
    @Test void disabledWorkflowCannotSubmitViewOrDecideButWithdrawRemainsAvailable() {
        var s=service(false); var r=review(); when(reviews.findById(r.getId())).thenReturn(Optional.of(r));
        assertThrows(AccessDeniedException.class,()->s.submit("owner","one",0L,true));
        assertThrows(AccessDeniedException.class,()->s.detail("admin",r.getId()));
        assertThrows(AccessDeniedException.class,()->s.decide("admin",r.getId(),0L,true,EnumSet.allOf(MemoryReviewService.Category.class),null));
        assertEquals(MemoryReviewEntity.Status.WITHDRAWN,s.withdraw("owner",r.getId(),0L).status());
        assertNull(r.getSnapshot()); verifyNoInteractions(homes);
    }
    @Test void dailySubmissionLimitFailsClosed() throws Exception {
        var h=new PetHomeEntity(); h.setUserId("owner"); h.setVersion(0L);
        h.setDocument(json.writeValueAsString(new PetHomeDocument("pet","","",false,List.of(new PetHomeDocument.Entry("one","test","text","",false)))));
        when(homes.findById("owner")).thenReturn(Optional.of(h)); when(reviews.findByUserId("owner")).thenReturn(List.of());
        when(reviews.countByUserIdAndSubmittedAtAfter(eq("owner"),any())).thenReturn(20L);
        assertThrows(IllegalArgumentException.class,()->service(true).submit("owner","one",0L,true));
        verify(reviews,never()).saveAndFlush(any());
    }
    @Test void snapshotExpiresAfterThirtyDaysAndOldMetadataIsPurgedWithoutReadingContent() {
        var r=review(); r.setSubmittedAt(Instant.now().minus(31,ChronoUnit.DAYS));
        var old=review(); old.setSubmittedAt(Instant.now().minus(91,ChronoUnit.DAYS));
        when(reviews.findBySubmittedAtBeforeAndSnapshotIsNotNull(any(),any())).thenReturn(List.of(r));
        when(reviews.findBySubmittedAtBefore(any(),any())).thenReturn(List.of(old));
        service(true).purgeExpired();
        assertEquals(MemoryReviewEntity.Status.EXPIRED,r.getStatus()); assertNull(r.getSnapshot());
        verify(audit).deleteByReviewId(old.getId()); verify(reviews).delete(old); verifyNoInteractions(homes);
    }
    @Test void retiredWorkflowStillPurgesExpiredLegacySnapshots() {
        var legacy=review(); legacy.setSubmittedAt(Instant.now().minus(31,ChronoUnit.DAYS));
        when(reviews.findBySubmittedAtBeforeAndSnapshotIsNotNull(any(),any())).thenReturn(List.of(legacy));
        when(reviews.findBySubmittedAtBefore(any(),any())).thenReturn(List.of());
        service(false).purgeExpired();
        assertNull(legacy.getSnapshot());
        assertEquals(MemoryReviewEntity.Status.EXPIRED,legacy.getStatus());
        verifyNoInteractions(homes);
    }
    @Test void missingConsentDoesNotReadAnyPrivateHome() {
        assertThrows(IllegalArgumentException.class,()->service(true).submit("owner","one",0L,false));
        verifyNoInteractions(homes,reviews,audit);
    }
}
