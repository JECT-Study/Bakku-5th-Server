package com.ject.user.application;

import com.ject.user.application.port.WishlistKeywordRepository;
import com.ject.user.domain.domain.WishlistKeyword;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

class FakeWishlistKeywordRepository implements WishlistKeywordRepository {

    private final List<WishlistKeyword> store = new ArrayList<>();
    private long sequence = 0;

    @Override
    public List<WishlistKeyword> findAllByMemberId(Long memberId) {
        return store.stream()
                .filter(keyword -> Objects.equals(keyword.getMemberId(), memberId))
                .toList();
    }

    @Override
    public int countByMemberId(Long memberId) {
        return findAllByMemberId(memberId).size();
    }

    @Override
    public boolean existsByNormalized(Long memberId, String normalized) {
        return findAllByMemberId(memberId).stream()
                .anyMatch(keyword -> keyword.getNormalized().equals(normalized));
    }

    @Override
    public Optional<WishlistKeyword> saveIfAbsent(WishlistKeyword keyword) {
        if (existsByNormalized(keyword.getMemberId(), keyword.getNormalized())) {
            return Optional.empty();
        }
        WishlistKeyword saved = WishlistKeyword.restore(++sequence, keyword.getMemberId(), keyword.getKeyword(),
                keyword.getNormalized(), keyword.getCreatedAt());
        store.add(saved);
        return Optional.of(saved);
    }

    @Override
    public boolean delete(Long memberId, Long keywordId) {
        return store.removeIf(keyword -> Objects.equals(keyword.getMemberId(), memberId)
                && Objects.equals(keyword.getId(), keywordId));
    }
}
