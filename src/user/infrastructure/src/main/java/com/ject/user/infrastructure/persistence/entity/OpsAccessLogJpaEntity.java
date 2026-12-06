package com.ject.user.infrastructure.persistence.entity;

import com.ject.common.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * 운영 전용 경로 열람 · 조치 기록. 남기기만 하고 바꾸지 않는다 (PM 12/04, 1년 이상 보관).
 */
@Entity
@Table(name = "user_ops_access_log")
public class OpsAccessLogJpaEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor", nullable = false, length = 50, updatable = false)
    private String actor;

    @Column(name = "method", nullable = false, length = 10, updatable = false)
    private String method;

    @Column(name = "path", nullable = false, length = 255, updatable = false)
    private String path;

    @Column(name = "query_string", length = 255, updatable = false)
    private String queryString;

    @Column(name = "status", nullable = false, updatable = false)
    private int status;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    protected OpsAccessLogJpaEntity() {
    }

    private OpsAccessLogJpaEntity(String actor, String method, String path, String queryString, int status,
                                  Instant requestedAt) {
        this.actor = actor;
        this.method = method;
        this.path = path;
        this.queryString = queryString;
        this.status = status;
        this.requestedAt = requestedAt;
    }

    public static OpsAccessLogJpaEntity create(String actor, String method, String path, String queryString,
                                               int status, Instant requestedAt) {
        return new OpsAccessLogJpaEntity(actor, method, path, queryString, status, requestedAt);
    }

    public Long getId() {
        return id;
    }

    public String getActor() {
        return actor;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getQueryString() {
        return queryString;
    }

    public int getStatus() {
        return status;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }
}
