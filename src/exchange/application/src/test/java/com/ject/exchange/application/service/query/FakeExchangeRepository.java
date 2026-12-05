package com.ject.exchange.application.service.query;

import com.ject.exchange.domain.domain.exchange.Exchange;
import com.ject.exchange.domain.domain.exchange.ExchangeStatus;
import com.ject.exchange.domain.repository.ExchangeRepository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 테스트용 가짜 교환 저장소. Handler가 무엇을 저장했는지 DB 없이 확인한다.
 * 테스트는 id가 채워진 교환만 미리 넣으므로 저장한 객체를 그대로 보관한다.
 */
class FakeExchangeRepository implements ExchangeRepository {

    private final Map<Long, Exchange> store = new HashMap<>();
    private int saveCount = 0;

    @Override
    public Exchange save(Exchange exchange) {
        if (exchange.getId() == null) {
            throw new IllegalStateException("이 테스트는 id가 있는 교환만 저장한다");
        }
        store.put(exchange.getId(), exchange);
        saveCount++;
        return exchange;
    }

    @Override
    public Optional<Exchange> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    /** 잠금은 DB에서만 의미가 있으므로 Fake는 findById와 같다. */
    @Override
    public Optional<Exchange> findByIdForUpdate(Long id) {
        return findById(id);
    }

    /** 교환이 요청한 글 ID만 돌려준다. 교환이 없으면 빈 값이다. */
    @Override
    public Optional<Long> findPostIdOf(Long id) {
        return Optional.ofNullable(store.get(id)).map(Exchange::getPostId);
    }

    @Override
    public boolean existsCompletedByPostIdExcludingExchange(Long postId, Long excludedExchangeId) {
        return store.values().stream().anyMatch(exchange -> exchange.getPostId().equals(postId)
                && !exchange.getId().equals(excludedExchangeId)
                && exchange.getStatus() == ExchangeStatus.COMPLETED);
    }

    /** 테스트 준비용 저장. 저장 횟수에 포함하지 않는다. */
    void preload(Exchange exchange) {
        store.put(exchange.getId(), exchange);
    }

    int saveCount() {
        return saveCount;
    }

    @Override
    public List<Long> findIdsByOfferedSourcePostIdIn(Collection<Long> postIds) {
        return List.of();
    }

    @Override
    public List<Exchange> findActiveByPostIdOrderByCreatedAt(Long postId) {
        return store.values().stream()
                .filter(exchange -> exchange.getPostId().equals(postId))
                .filter(exchange -> exchange.getStatus() == ExchangeStatus.ACTIVE)
                .sorted(java.util.Comparator.comparing(Exchange::getCreatedAt).thenComparing(Exchange::getId))
                .toList();
    }
}
