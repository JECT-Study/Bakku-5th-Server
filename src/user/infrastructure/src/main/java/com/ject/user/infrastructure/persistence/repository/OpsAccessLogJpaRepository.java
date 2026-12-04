package com.ject.user.infrastructure.persistence.repository;

import com.ject.user.infrastructure.persistence.entity.OpsAccessLogJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpsAccessLogJpaRepository extends JpaRepository<OpsAccessLogJpaEntity, Long> {
}
