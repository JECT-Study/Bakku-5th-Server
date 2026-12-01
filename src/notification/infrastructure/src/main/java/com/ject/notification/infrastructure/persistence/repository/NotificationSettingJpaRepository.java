package com.ject.notification.infrastructure.persistence.repository;

import com.ject.notification.domain.domain.NotificationSettingType;
import com.ject.notification.infrastructure.persistence.entity.NotificationSettingJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationSettingJpaRepository extends JpaRepository<NotificationSettingJpaEntity, Long> {

    List<NotificationSettingJpaEntity> findAllByMemberId(Long memberId);

    Optional<NotificationSettingJpaEntity> findByMemberIdAndType(Long memberId, NotificationSettingType type);

    /**
     * (member_id, type) 유일 제약으로 끈 회원만 한 번에 고른다. 행이 없으면 켜짐이라 결과에 들어오지 않는다.
     */
    @Query("""
            SELECT s.memberId FROM NotificationSettingJpaEntity s
            WHERE s.type = :type AND s.memberId IN :memberIds AND s.enabled = false
            """)
    List<Long> findDisabledMemberIds(@Param("type") NotificationSettingType type,
                                     @Param("memberIds") List<Long> memberIds);
}
