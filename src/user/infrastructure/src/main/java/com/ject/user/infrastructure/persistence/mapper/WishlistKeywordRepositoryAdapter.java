package com.ject.user.infrastructure.persistence.mapper;

import com.ject.user.application.port.WishlistKeywordRepository;
import com.ject.user.domain.domain.WishlistKeyword;
import com.ject.user.infrastructure.persistence.entity.WishlistKeywordJpaEntity;
import com.ject.user.infrastructure.persistence.repository.WishlistKeywordJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class WishlistKeywordRepositoryAdapter implements WishlistKeywordRepository {

    private final WishlistKeywordJpaRepository wishlistKeywordJpaRepository;

    public WishlistKeywordRepositoryAdapter(WishlistKeywordJpaRepository wishlistKeywordJpaRepository) {
        this.wishlistKeywordJpaRepository = wishlistKeywordJpaRepository;
    }

    @Override
    public List<WishlistKeyword> findAllByMemberId(Long memberId) {
        return wishlistKeywordJpaRepository.findAllByMemberIdOrderByIdAsc(memberId).stream()
                .map(WishlistKeywordRepositoryAdapter::toDomain)
                .toList();
    }

    @Override
    public int countByMemberId(Long memberId) {
        return wishlistKeywordJpaRepository.countByMemberId(memberId);
    }

    @Override
    public boolean existsByNormalized(Long memberId, String normalized) {
        return wishlistKeywordJpaRepository.existsByMemberIdAndNormalizedKeyword(memberId, normalized);
    }

    @Override
    public Optional<WishlistKeyword> saveIfAbsent(WishlistKeyword keyword) {
        int inserted = wishlistKeywordJpaRepository.insertIfAbsent(keyword.getMemberId(), keyword.getKeyword(),
                keyword.getNormalized(), keyword.getCreatedAt());
        if (inserted == 0) {
            return Optional.empty();
        }
        // native INSERT는 만들어진 id를 돌려주지 않아, 방금 넣은 행을 다시 읽는다
        return wishlistKeywordJpaRepository
                .findByMemberIdAndNormalizedKeyword(keyword.getMemberId(), keyword.getNormalized())
                .map(WishlistKeywordRepositoryAdapter::toDomain);
    }

    @Override
    public boolean delete(Long memberId, Long keywordId) {
        return wishlistKeywordJpaRepository.delete(memberId, keywordId) > 0;
    }

    private static WishlistKeyword toDomain(WishlistKeywordJpaEntity entity) {
        return WishlistKeyword.restore(entity.getId(), entity.getMemberId(), entity.getKeyword(),
                entity.getNormalizedKeyword(), entity.getCreatedAt());
    }
}
