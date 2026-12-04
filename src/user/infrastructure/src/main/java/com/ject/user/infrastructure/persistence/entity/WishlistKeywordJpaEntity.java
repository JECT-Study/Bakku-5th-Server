package com.ject.user.infrastructure.persistence.entity;

import com.ject.common.jpa.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_wishlist_keyword")
public class WishlistKeywordJpaEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, updatable = false)
    private Long memberId;

    @Column(name = "keyword", nullable = false, length = 20, updatable = false)
    private String keyword;

    @Column(name = "normalized_keyword", nullable = false, length = 20, updatable = false)
    private String normalizedKeyword;

    protected WishlistKeywordJpaEntity() {
    }

    public Long getId() {
        return id;
    }

    public Long getMemberId() {
        return memberId;
    }

    public String getKeyword() {
        return keyword;
    }

    public String getNormalizedKeyword() {
        return normalizedKeyword;
    }
}
