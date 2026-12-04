package com.ject.user.infrastructure.persistence.mapper;

import com.ject.user.application.dto.OpsAccess;
import com.ject.user.application.dto.OpsAccessPage;
import com.ject.user.application.port.OpsAccessLogRepository;
import com.ject.user.infrastructure.persistence.entity.OpsAccessLogJpaEntity;
import com.ject.user.infrastructure.persistence.repository.OpsAccessLogJpaRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class OpsAccessLogRepositoryAdapter implements OpsAccessLogRepository {

    private final OpsAccessLogJpaRepository opsAccessLogJpaRepository;

    public OpsAccessLogRepositoryAdapter(OpsAccessLogJpaRepository opsAccessLogJpaRepository) {
        this.opsAccessLogJpaRepository = opsAccessLogJpaRepository;
    }

    /**
     * 칸보다 긴 값은 {@link OpsAccess}가 이미 잘라 둔다.
     */
    @Override
    public void save(OpsAccess access) {
        opsAccessLogJpaRepository.save(OpsAccessLogJpaEntity.create(access.actor(), access.method(),
                access.path(), access.query(), access.status(), access.requestedAt()));
    }

    @Override
    public List<OpsAccessPage.OpsAccessItem> findPage(String actor, Long cursorId, int size) {
        return opsAccessLogJpaRepository.findPage(actor, cursorId, Limit.of(size)).stream()
                .map(entity -> new OpsAccessPage.OpsAccessItem(entity.getId(), entity.getActor(), entity.getMethod(),
                        entity.getPath(), entity.getQueryString(), entity.getStatus(), entity.getRequestedAt()))
                .toList();
    }
}
