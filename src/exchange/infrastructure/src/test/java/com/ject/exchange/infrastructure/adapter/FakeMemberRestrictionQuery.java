package com.ject.exchange.infrastructure.adapter;

import com.ject.user.application.dto.MemberRestriction;
import com.ject.user.application.query.MemberRestrictionQuery;

import java.util.HashSet;
import java.util.Set;

class FakeMemberRestrictionQuery implements MemberRestrictionQuery {

    private final Set<Long> restrictedMemberIds = new HashSet<>();

    @Override
    public MemberRestriction getRestriction(Long memberId) {
        return restrictedMemberIds.contains(memberId)
                ? new MemberRestriction(true, MemberRestriction.RestrictionReason.OTHER, null)
                : MemberRestriction.none();
    }

    void restrict(Long memberId) {
        restrictedMemberIds.add(memberId);
    }
}
