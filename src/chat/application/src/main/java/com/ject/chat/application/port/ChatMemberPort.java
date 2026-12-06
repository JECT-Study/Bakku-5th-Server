package com.ject.chat.application.port;

import com.ject.chat.application.dto.ChatMemberInfo;
import com.ject.chat.application.dto.ChatMemberRestriction;
import com.ject.chat.application.dto.ChatMemberUsageStatus;

import java.util.Collection;
import java.util.List;

/**
 * user BC의 회원 정보를 조회하는 Port
 */
public interface ChatMemberPort {

    /**
     * 회원 요약을 조회한다. 탈퇴한 회원도 {@link ChatMemberInfo#withdrawn()} true로 반환한다
     */
    ChatMemberInfo getSummary(Long memberId);

    /**
     * 여러 회원의 요약을 한 번에 조회한다 (N+1 방지, CH-1 목록 조립용). 요청한 id마다 하나씩 반환하며 순서는
     * 보장하지 않는다
     */
    List<ChatMemberInfo> getSummaries(Collection<Long> memberIds);

    /**
     * 두 회원 중 한쪽이라도 상대를 차단했는지 (양방향)
     */
    boolean isBlocked(Long memberId, Long counterpartId);

    /**
     * 이 회원과 차단 관계인 회원 id 목록 (양방향). CH-1 목록·총 안 읽은 수에서 제외할 상대를 한 번에 가져온다
     */
    List<Long> getBlockRelatedMemberIds(Long memberId);

    /**
     * 회원의 이용 제한 여부를 조회한다
     */
    ChatMemberRestriction getRestriction(Long memberId);

    /**
     * 로그인 회원 본인의 이용 상태(노쇼·경고·이용 제한)를 조회한다 (CH-2, #275). 본인에게만 주는 값이라 조회하는
     * 회원 자신의 id로만 호출한다
     */
    ChatMemberUsageStatus getUsageStatus(Long memberId);
}
