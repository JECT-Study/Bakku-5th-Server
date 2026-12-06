# 채팅 WebSocket/STOMP 연동 가이드

기계 판독 계약은 [chat-v1.yaml](../../src/app/src/main/resources/static/asyncapi/chat-v1.yaml)에 있다. 이 문서는 FE가 연결, 구독, 전송, 읽음, 재연결을 구현할 때 필요한 실행 순서와 REST 역할 경계를 설명한다.

## 문서 UI 보기

애플리케이션 실행 후 다음 경로에서 확인한다.

- AsyncAPI HTML 문서: `/asyncapi/index.html`
- AsyncAPI 원본 계약: `/asyncapi/chat-v1.yaml`

`chat-v1.yaml`을 수정했으면 다음 고정 버전 명령으로 HTML 문서를 다시 생성해 `src/app/src/main/resources/static/asyncapi/`에 반영한다.

```sh
npx --yes @asyncapi/cli@5.0.7 generate fromTemplate \
  src/app/src/main/resources/static/asyncapi/chat-v1.yaml \
  @asyncapi/html-template@3.5.4 \
  --output <temporary-output> --force-write --no-interactive
```

생성된 `index.html`, `css/global.min.css`, `css/asyncapi.min.css`, `js/app.js`, `js/asyncapi-ui.min.js`를 `src/app/src/main/resources/static/asyncapi/` 아래 같은 경로에 덮어쓴다.

## 구현 상태

| 계약 | 상태 |
|---|---|
| `/ws` raw WebSocket endpoint | 구현됨 |
| STOMP CONNECT Bearer 인증 | 구현됨 |
| `/user/queue/chat-rooms/{chatRoomId}` 구독과 현재 참여 권한 검사 | 구현됨 |
| STOMP ERROR header/body와 오류 후 연결 종료 | 구현됨 |
| 메시지 SEND handler (TEXT·IMAGE·PLACE) | 구현됨 |
| 읽음 위치 SEND handler | 구현됨 |
| `/user/queue/chat-errors` 구독·명령 오류 전송 | 구현됨 |
| `MESSAGE_CREATED` 방 이벤트 발행 | 구현됨 |
| CARD·SYSTEM `MESSAGE_CREATED`, CARD `MESSAGE_UPDATED` 방 이벤트 발행 | 구현됨 |
| `ROOM_STATE_UPDATED`, `COUNTERPART_STATUS_CHANGED` 실제 발행 | 부분 구현 (약속 확정·취소, 교환 완료, 대상/첨부 교환글 수정·삭제, 알림 변경, 명시적 나가기) |
| `/user/queue/chat-rooms` 목록 구독 허용 | 구현됨 |
| 사용자 채팅 목록 이벤트(`ROOM_SUMMARY_UPDATED`, `ROOM_REMOVED`, `TOTAL_UNREAD_COUNT_UPDATED`) 실제 발행 | 부분 구현 (메시지·읽음·알림 변경·명시적 나가기) |

문서에 `planned`로 표시된 destination을 현재 서버에 보내면 정상 동작한다고 가정하면 안 된다. 이 문서는 후속 WebSocket 기능이 따라야 할 확정 공개 계약이다. 서버가 만든 CARD·SYSTEM 메시지는 원본 상태 변경 커밋 뒤 저장되며, 저장 커밋 뒤 현재 참여자에게만 전달된다.

## 1. 연결과 기본 구독

운영에서는 REST API와 같은 host의 `wss://{apiHost}/ws`, 로컬에서는 `ws://localhost:8080/ws`를 사용한다. SockJS와 공개 `/topic/**`은 제공하지 않는다.

```text
CONNECT
accept-version:1.2
Authorization:Bearer {accessToken}

^@
```

HTTP handshake 성공은 인증 완료가 아니다. STOMP `CONNECTED`를 받은 뒤 다음 순서로 구독한다.

1. `/user/queue/chat-errors`
2. `/user/queue/chat-rooms`
3. 현재 화면의 `/user/queue/chat-rooms/{chatRoomId}`

구독 권한 오류는 STOMP `ERROR` 뒤 연결이 종료된다. CONNECT/SUBSCRIBE 오류 body는 REST `ApiResponse`가 아니라 다음 최소 형식이다.

```json
{
  "code": "CHAT_002",
  "message": "채팅방 참여자가 아닙니다."
}
```

ERROR native header에는 `code`, `status`, `message`, `content-type: application/json`이 함께 온다.

### 다중 session과 token 만료 경계

- access token 검증은 CONNECT 시점에만 수행한다. 연결을 유지하는 동안 만료 시각이 지났다는 사실만으로 서버가 기존 세션을 강제 종료하지 않는다. 다음 transport 단절이나 재연결 때 CONNECT가 다시 검증되고, 만료된 token은 그 시점에 `AUTH_002`로 거절된다.
- 같은 회원이 여러 기기·탭으로 동시에 연결하면 각 session은 독립적으로 CONNECT·SUBSCRIBE한다. `/user/queue/chat-errors`, `/user/queue/chat-rooms`, `/user/queue/chat-rooms/{chatRoomId}`는 Principal 단위 destination이므로 개인 이벤트·오류가 같은 회원의 모든 활성 session에 전달될 수 있다. 한 session이 끊겨도 나머지 session의 구독과 수신에는 영향이 없다. 다른 회원에게는 전달되지 않는다.
- 한 session이 같은 destination을 중복으로 SUBSCRIBE하는 것을 서버가 금지하지 않는다. 이 경우 broker가 같은 이벤트를 두 번 전달할 수 있다. 서버의 SEND 명령 처리와 저장은 멱등하므로 command가 두 번 실행되지는 않지만, 중복 delivery 제거는 FE 책임이며 메시지는 `messageId`, 이벤트는 `eventId`로 제거한다.

## 2. 메시지 보내기

클라이언트는 UUID v7 `requestId`와 `clientMessageId`를 생성하고 낙관적 말풍선을 먼저 표시한다.

```text
SEND
destination:/app/chat-rooms/5/messages
content-type:application/json

{
  "requestId": "019adcd7-4c00-7000-8000-000000000001",
  "clientMessageId": "019adcd7-4c00-7000-8000-000000000002",
  "type": "TEXT",
  "text": "내일 오후 3시 괜찮으세요?"
}
^@
```

성공 여부는 STOMP receipt가 아니라 방 구독으로 돌아오는 `MESSAGE_CREATED`로 판단한다.

```json
{
  "eventId": "019adcd7-4c10-7000-8000-000000000003",
  "type": "MESSAGE_CREATED",
  "occurredAt": "2026-11-30T20:00:00+09:00",
  "chatRoomId": 5,
  "data": {
    "messageId": 121,
    "chatRoomId": 5,
    "senderUserId": 101,
    "type": "TEXT",
    "content": {
      "text": "내일 오후 3시 괜찮으세요?",
      "externalTradeDetected": false
    },
    "clientMessageId": "019adcd7-4c00-7000-8000-000000000002",
    "sentAt": "2026-11-30T20:00:00+09:00"
  }
}
```

- 같은 `clientMessageId`와 같은 내용의 재전송은 기존 메시지와 합친다.
- 같은 ID를 다른 방이나 다른 내용으로 사용하면 `CHAT_012`다.
- 실패한 낙관적 말풍선은 `requestId`로 `/user/queue/chat-errors`와 연결한다.
- 다시 보내기는 새 ID를 만들지 않고 원래 `requestId`, `clientMessageId`를 유지한다.

IMAGE는 `imageKeys` 1~5개, PLACE는 `place.name/lat/lng`와 선택적 `address`를 보낸다. `SYSTEM`, `CARD`는 서버만 생성한다.

## 3. 읽음 처리

방 진입 직후와 방을 보고 있는 동안 가장 큰 수신 `messageId`를 보낸다.

```text
SEND
destination:/app/chat-rooms/5/read
content-type:application/json

{
  "requestId": "019adcd8-1000-7000-8000-000000000001",
  "lastReadMessageId": 121
}
^@
```

`READ_POSITION_UPDATED`의 `readerUserId`가 상대 회원이면 내가 보낸 메시지 중 `lastReadMessageId` 이하의 읽지 않음 표시를 제거한다. 저장된 위치보다 작은 요청은 성공하되 위치를 되돌리지 않는다.

## 4. 방 이벤트

| 이벤트 | FE 처리 |
|---|---|
| `MESSAGE_CREATED` | `messageId` 중복 제거 후 시간순 삽입 |
| `MESSAGE_UPDATED` | 같은 `messageId`의 CARD/SYSTEM 상태 교체 |
| `READ_POSITION_UPDATED` | 해당 참여자의 마지막 읽음 위치 갱신 |
| `ROOM_STATE_UPDATED` | 입력창, + 메뉴, 나가기 영향, 알림 토글 갱신 |
| `COUNTERPART_STATUS_CHANGED` | 나감·탈퇴·제한·차단에 맞춰 상대 및 입력 상태 갱신 |

CARD payload는 `cardType`, `targetId`만 가진다. 버튼 상태와 상세 원본은 다음 REST API에서 조회한다.

| 카드 | targetId | 기준 REST API |
|---|---|---|
| `EXCHANGE_ITEMS` | exchangeId | `GET /api/v1/exchanges/{exchangeId}` |
| `APPOINTMENT_PROPOSAL` | appointmentId | `GET /api/v1/appointments/{appointmentId}` |
| `APPOINTMENT_CONFIRMED` | appointmentId | `GET /api/v1/appointments/{appointmentId}` |
| `APPOINTMENT_CHANGE` | changeId | 후속 약속 변경 API 계약 |
| `CANCELLATION_REQUEST` | cancellationId | 호환 enum이며 현재 취소는 즉시 처리 |
| `EXCHANGE_CONFIRMATION` | appointmentId | `GET /api/v1/appointments/{appointmentId}` |
| `EXCHANGE_COMPLETED` | exchangeId | `GET /api/v1/exchanges/{exchangeId}` |

카드 REST 조회가 끝나기 전에도 메시지 ID와 카드 종류를 기준으로 placeholder를 표시할 수 있어야 한다.

## 5. 채팅 목록 이벤트

`/user/queue/chat-rooms`는 필터 적용 전 개인 목록 상태를 전달한다.

- `ROOM_SUMMARY_UPDATED`: `ChatRoomSummaryResponse` 전체 스냅샷으로 행을 upsert한다.
- `ROOM_REMOVED`: 내가 나갔거나 내가 상대를 차단해 목록에서 제거한다.
- `TOTAL_UNREAD_COUNT_UPDATED`: 필터·페이지와 무관한 채팅 탭 배지 값을 교체한다.

부분 patch를 조합하지 않는다. 목록 행 이벤트의 전체 스냅샷을 서버 기준으로 사용한다.

## 6. 명령 오류

SEND 업무 오류는 `/user/queue/chat-errors`로 오며 연결을 종료하지 않는다.

```json
{
  "requestId": "019adcd7-4c00-7000-8000-000000000001",
  "destination": "/app/chat-rooms/5/messages",
  "code": "CHAT_011",
  "status": 403,
  "message": "이용이 제한되어 메시지를 보낼 수 없습니다.",
  "retryable": false,
  "occurredAt": "2026-11-30T20:00:01+09:00",
  "errors": []
}
```

`retryable: true`여도 같은 `requestId`와 `clientMessageId`를 사용한다. 토큰, Authorization 원문, 서버 예외 문장은 payload에 포함되지 않는다.

### 오류 코드

| 단계 | 조건 | 코드 | 연결 |
|---|---|---|---|
| CONNECT | 토큰 누락·빈 Bearer·다른 scheme | `AUTH_001` | 종료 |
| CONNECT | 만료 토큰 | `AUTH_002` | 종료 |
| CONNECT | 변조·형식 오류·Authorization 중복 | `AUTH_003` | 종료 |
| CONNECT | 영구 정지 회원 | `MEMBER_003` | 종료 |
| CONNECT | 없는 회원·탈퇴 회원 | `MEMBER_201` | 종료 |
| SUBSCRIBE | destination 형식 오류 | `COMMON_001` | 종료 |
| SUBSCRIBE | 없는 방 | `CHAT_001` | 종료 |
| SUBSCRIBE | 비참여·이미 퇴장 | `CHAT_002` | 종료 |
| CONNECT/SUBSCRIBE | 예상하지 못한 오류 | `INTERNAL_001` | 종료 |

| 명령 | 조건 | 코드 | 재시도 기본값 |
|---|---|---|---|
| 공통 | payload 형식·필드 검증 실패 | `COMMON_001`, `COMMON_002` | false |
| 공통 | 속도 제한 | `COMMON_003` | true |
| 공통 | 동일 요청 처리 중 | `COMMON_004` | true |
| 메시지·읽음 | 없는 방 | `CHAT_001` | false |
| 메시지·읽음 | 비참여자 | `CHAT_002` | false |
| 메시지 | 상대가 나감 | `CHAT_004` | false |
| 메시지 | 차단 관계 | `CHAT_005` | false |
| 메시지 | SYSTEM·CARD 등 클라이언트 전송 불가 타입 | `CHAT_006` | false |
| 읽음 | 다른 방의 메시지 ID | `CHAT_007` | false |
| 메시지 | 발신자가 이미 나감 | `CHAT_008` | false |
| 메시지 | 상대 탈퇴·영구 정지 | `CHAT_009` | false |
| 메시지 | 상대 이용 제한 | `CHAT_010` | false |
| 메시지 | 발신자 이용 제한 | `CHAT_011` | false |
| 메시지 | `clientMessageId`가 다른 방·내용에서 사용됨 | `CHAT_012` | false |
| 메시지 | 사용할 수 없는 이미지 key | `CHAT_013` | false |
| 공통 | 예상하지 못한 서버 오류 | `INTERNAL_001` | true |

`CHAT_003`은 기존 호환 코드지만 최신 정책에서는 다른 상대와 교환 완료된 방도 대화를 유지하므로 신규 STOMP 전송에서 사용하지 않는다. `CHAT_014`, `CHAT_015`는 게시글별 채팅 목록 REST 전용이다.

## 7. 재연결과 누락 복구

서버는 연결이 끊긴 동안 발생한 STOMP frame을 보관하거나 재전송하지 않는다. 재연결은 새 CONNECT이므로 인증과 방 구독 권한을 처음부터 다시 확인하며, 끊긴 동안 놓친 상태는 FE가 다음 순서의 REST 호출(CH-1·CH-2·CH-3)로 복구한다.

1. transport 종료 시 지수 백오프로 재연결한다.
2. `AUTH_002`면 REST 토큰 재발급 후 새 access token으로 CONNECT한다.
3. 오류 → 사용자 전역 → 현재 방 순서로 다시 구독한다.
4. 현재 방은 `GET /api/v1/chat-rooms/{chatRoomId}/messages?after={lastMessageId}`로 누락 메시지를 받는다.
5. `GET /api/v1/members/me/chat-rooms`로 목록과 전체 안 읽은 수를 다시 맞춘다.

STOMP 발행은 저장 커밋 후 best-effort다. 연결 단절이나 발행 실패로 CARD·SYSTEM 이벤트를 놓쳐도 CH-3 메시지 이력의 같은 `messageId`와 최종 payload가 복구 기준이다.
6. 현재 화면이면 `GET /api/v1/chat-rooms/{chatRoomId}`로 입력 가능 여부와 나가기 영향을 다시 맞춘다.

정렬·중복 기준은 다음과 같다.

- 방 메시지 순서: `messageId`
- 메시지 중복: `messageId`
- 낙관적 메시지 reconciliation: `clientMessageId`
- 이벤트 중복: `eventId`
- 서로 다른 destination 사이의 전역 순서: 보장하지 않음

## 8. REST와 WebSocket 역할

| API | 역할 |
|---|---|
| CH-1 채팅 목록 | 최초 목록, 필터·페이지, 재연결 동기화 |
| CH-2 채팅방 상세 | 방 진입 시 권한·화면 상태 스냅샷 |
| CH-3 메시지 목록 | 과거 이력과 `after` 누락 복구 |
| CH-4 메시지 전송 | STOMP 구현 전 현행 경로. 최종 FE에서는 STOMP와 동시 사용 금지 |
| CH-5 읽음 처리 | STOMP 구현 전 현행 경로. 최종 FE에서는 STOMP와 동시 사용 금지 |
| CH-6 방 알림 | REST 명령 유지, 결과는 목록·방 이벤트로 반영 |
| CH-7 나가기 | REST 명령 유지, 결과는 방 제거·상대 상태 이벤트로 반영 |
| 교환·약속·완료·취소 | REST 명령 유지, CARD/SYSTEM/ROOM 이벤트로 결과 전파 |

REST 응답과 STOMP 이벤트가 같은 변경을 알려도 서버 상태는 REST 조회 결과와 최신 `messageId`를 기준으로 수렴시킨다.
