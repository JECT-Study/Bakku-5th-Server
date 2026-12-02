package com.ject.user.infrastructure.persistence.repository;

import com.ject.user.infrastructure.persistence.entity.WishlistKeywordJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WishlistKeywordJpaRepository extends JpaRepository<WishlistKeywordJpaEntity, Long> {

    List<WishlistKeywordJpaEntity> findAllByMemberIdOrderByIdAsc(Long memberId);

    int countByMemberId(Long memberId);

    boolean existsByMemberIdAndNormalizedKeyword(Long memberId, String normalizedKeyword);

    /**
     * @return 추가한 행 수. 이미 등록한 키워드면 0
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(nativeQuery = true, value = """
            INSERT INTO user_wishlist_keyword
                (member_id, keyword, normalized_keyword, created_at, updated_at)
            VALUES (:memberId, :keyword, :normalizedKeyword, :createdAt, :createdAt)
            ON CONFLICT (member_id, normalized_keyword) DO NOTHING
            """)
    int insertIfAbsent(@Param("memberId") Long memberId, @Param("keyword") String keyword,
                       @Param("normalizedKeyword") String normalizedKeyword,
                       @Param("createdAt") Instant createdAt);

    Optional<WishlistKeywordJpaEntity> findByMemberIdAndNormalizedKeyword(Long memberId, String normalizedKeyword);

    /**
     * @return 지운 행 수. 내 키워드가 아니거나 없으면 0
     */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM WishlistKeywordJpaEntity k WHERE k.memberId = :memberId AND k.id = :keywordId")
    int delete(@Param("memberId") Long memberId, @Param("keywordId") Long keywordId);
}
