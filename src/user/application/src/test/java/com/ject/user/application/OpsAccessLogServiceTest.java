package com.ject.user.application;

import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.dto.OpsAccessPage;
import com.ject.user.application.port.OpsAccessLogRepository;
import com.ject.user.application.service.OpsAccessLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpsAccessLogServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");

    private FakeOpsAccessLogRepository repository;
    private OpsAccessLogService service;

    @BeforeEach
    void setUp() {
        repository = new FakeOpsAccessLogRepository();
        service = new OpsAccessLogService(repository);
    }

    @Test
    @DisplayName("요청한 개수보다 한 건 더 가져와 다음 쪽이 있는지 알린다")
    void getAccesses_hasNext() {
        // given
        repository.items = items(3);

        // when
        OpsAccessPage page = service.getAccesses(null, null, 2);

        // then
        assertEquals(2, page.accesses().size());
        assertTrue(page.hasNext());
        assertEquals(page.accesses().getLast().accessId(), page.nextCursor());
        assertEquals(3, repository.lastSize);
    }

    @Test
    @DisplayName("더 없으면 다음 커서를 주지 않는다")
    void getAccesses_lastPage() {
        // given
        repository.items = items(2);

        // when
        OpsAccessPage page = service.getAccesses(null, 10L, 5);

        // then
        assertEquals(2, page.accesses().size());
        assertFalse(page.hasNext());
        assertNull(page.nextCursor());
        assertEquals(10L, repository.lastCursor);
    }

    @Test
    @DisplayName("개수는 1~100으로 맞추고, 빈 운영자 이름은 전체 조회로 본다")
    void getAccesses_limitsSizeAndActor() {
        // given
        repository.items = List.of();

        // when
        service.getAccesses("  ", null, 500);

        // then
        assertEquals(101, repository.lastSize);
        assertNull(repository.lastActor);

        // when
        service.getAccesses(" 채영 ", null, 0);

        // then
        assertEquals(2, repository.lastSize);
        assertEquals("채영", repository.lastActor);
    }

    @Test
    @DisplayName("기록은 저장소에 그대로 넘긴다")
    void record() {
        // given
        OpsAccess access = new OpsAccess("채영", "GET", "/api/ops/reports", null, 200, NOW);

        // when
        service.record(access);

        // then
        assertEquals(List.of(access), repository.saved);
    }

    private static List<OpsAccessPage.OpsAccessItem> items(int count) {
        List<OpsAccessPage.OpsAccessItem> items = new ArrayList<>();
        for (int i = count; i > 0; i--) {
            items.add(new OpsAccessPage.OpsAccessItem((long) i, "채영", "GET", "/api/ops/reports", null, 200, NOW));
        }
        return items;
    }

    private static class FakeOpsAccessLogRepository implements OpsAccessLogRepository {

        private final List<OpsAccess> saved = new ArrayList<>();
        private List<OpsAccessPage.OpsAccessItem> items = List.of();
        private String lastActor;
        private Long lastCursor;
        private int lastSize;

        @Override
        public void save(OpsAccess access) {
            saved.add(access);
        }

        @Override
        public List<OpsAccessPage.OpsAccessItem> findPage(String actor, Long cursorId, int size) {
            lastActor = actor;
            lastCursor = cursorId;
            lastSize = size;
            return items.size() > size ? items.subList(0, size) : items;
        }
    }
}
