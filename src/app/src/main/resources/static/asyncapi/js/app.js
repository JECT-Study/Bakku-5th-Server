
    const schema = {
  "asyncapi": "3.1.0",
  "id": "urn:bakku:chat-websocket-api",
  "info": {
    "title": "Bakku Chat WebSocket/STOMP API",
    "version": "1.0.0",
    "description": "바꾸 1:1 채팅의 WebSocket/STOMP 공개 계약이다.\n\n`/ws` transport, CONNECT 인증, 방별 구독, 메시지 전송(TEXT·IMAGE·PLACE) SEND 명령,\n명령 오류(`/user/queue/chat-errors`) 구독·전송, `MESSAGE_CREATED`·`MESSAGE_UPDATED`·\n`READ_POSITION_UPDATED` 방 이벤트는 구현되어 있다. `ROOM_STATE_UPDATED`·\n`COUNTERPART_STATUS_CHANGED` 방 이벤트와 `ROOM_SUMMARY_UPDATED`·`ROOM_REMOVED`·\n`TOTAL_UNREAD_COUNT_UPDATED` 사용자 전역 목록 이벤트는 각 channel·operation의\n`x-implemented-scope`에 적힌 원인 범위만 구현되어 있다. CARD·SYSTEM 메시지는 도메인 상태\n변경이 커밋된 뒤 저장되고, 그 저장 트랜잭션이 커밋된 뒤 현재 참여자에게 발행된다.\n\nSTOMP CONNECT native header에 `Authorization: Bearer {accessToken}`을 정확히 하나 보낸다.\nHTTP WebSocket handshake 성공이 아니라 STOMP `CONNECTED` 수신을 인증 성공으로 본다.\n",
    "tags": [
      {
        "name": "connection",
        "description": "STOMP 연결·인증·구독 기반"
      },
      {
        "name": "command",
        "description": "클라이언트가 서버로 보내는 명령"
      },
      {
        "name": "room-event",
        "description": "채팅방 단위 실시간 이벤트"
      },
      {
        "name": "user-event",
        "description": "사용자별 채팅 목록 실시간 이벤트"
      }
    ],
    "externalDocs": {
      "description": "FE 연결·재연결 및 REST 역할 경계 가이드",
      "url": "https://github.com/JECT-Study/Bakku-5th-Server/blob/develop/docs/asyncapi/README.md"
    }
  },
  "defaultContentType": "application/json",
  "servers": {
    "production": {
      "host": "{apiHost}",
      "pathname": "/ws",
      "protocol": "wss",
      "protocolVersion": "13",
      "description": "운영 API와 같은 host의 raw WebSocket endpoint. SockJS는 사용하지 않는다.",
      "variables": {
        "apiHost": {
          "description": "운영 API host. 실제 환경 값은 배포 설정에서 주입한다.",
          "default": "api.example.invalid"
        }
      },
      "security": [
        {
          "type": "http",
          "scheme": "bearer",
          "bearerFormat": "JWT",
          "description": "HTTP handshake header가 아니라 STOMP CONNECT native `Authorization` header에 사용한다.\n값은 정확히 하나의 `Bearer {accessToken}`이어야 하며 회원 ID 계열 client header는 무시한다.\n"
        }
      ],
      "tags": [
        {
          "name": "connection"
        }
      ],
      "x-stomp-version": "1.2",
      "x-stomp-heartbeat": "10000,10000",
      "x-heartbeat-timeout-action": "close-transport",
      "x-heartbeat-recovery": "reconnect-and-REST-CH-1-CH-2-CH-3",
      "x-implementation-status": "implemented",
      "x-token-expiry-policy": "validate-on-connect",
      "x-recovery-source": "REST-CH-1-CH-2-CH-3"
    },
    "local": {
      "host": "localhost:8080",
      "pathname": "/ws",
      "protocol": "ws",
      "protocolVersion": "13",
      "description": "로컬 개발 endpoint",
      "security": [
        "$ref:$.servers.production.security[0]"
      ],
      "tags": [
        {
          "name": "connection"
        }
      ],
      "x-stomp-version": "1.2",
      "x-stomp-heartbeat": "10000,10000",
      "x-heartbeat-timeout-action": "close-transport",
      "x-heartbeat-recovery": "reconnect-and-REST-CH-1-CH-2-CH-3",
      "x-implementation-status": "implemented",
      "x-token-expiry-policy": "validate-on-connect",
      "x-recovery-source": "REST-CH-1-CH-2-CH-3"
    }
  },
  "channels": {
    "chatMessageCommand": {
      "address": "/app/chat-rooms/{chatRoomId}/messages",
      "title": "채팅 메시지 전송",
      "description": "TEXT, IMAGE, PLACE 메시지를 저장하도록 요청한다.",
      "parameters": {
        "chatRoomId": {
          "description": "양의 Long 채팅방 ID",
          "location": "$message.header#/destination"
        }
      },
      "messages": {
        "sendChatMessageCommand": {
          "name": "SendChatMessageCommand",
          "title": "메시지 전송 명령",
          "summary": "TEXT, IMAGE, PLACE 중 하나를 보낸다.",
          "contentType": "application/json",
          "correlationId": {
            "location": "$message.payload#/requestId"
          },
          "payload": {
            "oneOf": [
              {
                "type": "object",
                "additionalProperties": false,
                "required": [
                  "requestId",
                  "clientMessageId",
                  "type",
                  "text"
                ],
                "properties": {
                  "requestId": {
                    "type": "string",
                    "format": "uuid",
                    "pattern": "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-7[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$",
                    "description": "UUID version 7",
                    "x-parser-schema-id": "UuidV7"
                  },
                  "clientMessageId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                  "type": {
                    "const": "TEXT",
                    "x-parser-schema-id": "<anonymous-schema-2>"
                  },
                  "text": {
                    "type": "string",
                    "minLength": 1,
                    "maxLength": 1000,
                    "pattern": ".*\\S.*",
                    "x-parser-schema-id": "<anonymous-schema-3>"
                  }
                },
                "x-parser-schema-id": "SendTextMessageCommand"
              },
              {
                "type": "object",
                "additionalProperties": false,
                "required": [
                  "requestId",
                  "clientMessageId",
                  "type",
                  "imageKeys"
                ],
                "properties": {
                  "requestId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                  "clientMessageId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                  "type": {
                    "const": "IMAGE",
                    "x-parser-schema-id": "<anonymous-schema-4>"
                  },
                  "imageKeys": {
                    "type": "array",
                    "minItems": 1,
                    "maxItems": 5,
                    "uniqueItems": true,
                    "items": {
                      "type": "string",
                      "minLength": 1,
                      "x-parser-schema-id": "<anonymous-schema-6>"
                    },
                    "x-parser-schema-id": "<anonymous-schema-5>"
                  }
                },
                "x-parser-schema-id": "SendImageMessageCommand"
              },
              {
                "type": "object",
                "additionalProperties": false,
                "required": [
                  "requestId",
                  "clientMessageId",
                  "type",
                  "place"
                ],
                "properties": {
                  "requestId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                  "clientMessageId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                  "type": {
                    "const": "PLACE",
                    "x-parser-schema-id": "<anonymous-schema-7>"
                  },
                  "place": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "name",
                      "lat",
                      "lng"
                    ],
                    "properties": {
                      "name": {
                        "type": "string",
                        "minLength": 1,
                        "maxLength": 100,
                        "x-parser-schema-id": "<anonymous-schema-8>"
                      },
                      "address": {
                        "oneOf": [
                          {
                            "type": "string",
                            "x-parser-schema-id": "<anonymous-schema-9>"
                          },
                          {
                            "type": "null",
                            "x-parser-schema-id": "<anonymous-schema-10>"
                          }
                        ],
                        "x-parser-schema-id": "NullableString"
                      },
                      "lat": {
                        "type": "number",
                        "format": "double",
                        "minimum": -90,
                        "maximum": 90,
                        "x-parser-schema-id": "<anonymous-schema-11>"
                      },
                      "lng": {
                        "type": "number",
                        "format": "double",
                        "minimum": -180,
                        "maximum": 180,
                        "x-parser-schema-id": "<anonymous-schema-12>"
                      }
                    },
                    "x-parser-schema-id": "Place"
                  }
                },
                "x-parser-schema-id": "SendPlaceMessageCommand"
              }
            ],
            "discriminator": "type",
            "x-parser-schema-id": "SendChatMessageCommand"
          },
          "x-stomp-command": "SEND",
          "x-parser-unique-object-id": "sendChatMessageCommand"
        }
      },
      "x-stomp-command": "SEND",
      "x-implementation-status": "implemented",
      "x-parser-unique-object-id": "chatMessageCommand"
    },
    "readPositionCommand": {
      "address": "/app/chat-rooms/{chatRoomId}/read",
      "title": "읽음 위치 갱신",
      "description": "마지막으로 확인한 메시지 ID를 단조 증가시킨다.",
      "parameters": {
        "chatRoomId": "$ref:$.channels.chatMessageCommand.parameters.chatRoomId"
      },
      "messages": {
        "updateReadPositionCommand": {
          "name": "UpdateReadPositionCommand",
          "title": "읽음 위치 갱신 명령",
          "contentType": "application/json",
          "correlationId": {
            "location": "$message.payload#/requestId"
          },
          "payload": {
            "type": "object",
            "additionalProperties": false,
            "required": [
              "requestId",
              "lastReadMessageId"
            ],
            "properties": {
              "requestId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
              "lastReadMessageId": {
                "type": "integer",
                "format": "int64",
                "minimum": 1,
                "x-parser-schema-id": "PositiveLong"
              }
            },
            "x-parser-schema-id": "UpdateReadPositionCommand"
          },
          "x-stomp-command": "SEND",
          "x-parser-unique-object-id": "updateReadPositionCommand"
        }
      },
      "x-stomp-command": "SEND",
      "x-implementation-status": "implemented",
      "x-parser-unique-object-id": "readPositionCommand"
    },
    "roomEvents": {
      "address": "/user/queue/chat-rooms/{chatRoomId}",
      "title": "채팅방 이벤트 구독",
      "description": "현재 참여 중인 채팅방만 구독할 수 있는 사용자별 destination이다.",
      "parameters": {
        "chatRoomId": "$ref:$.channels.chatMessageCommand.parameters.chatRoomId"
      },
      "messages": {
        "messageCreatedEvent": {
          "name": "MessageCreatedEvent",
          "title": "메시지 생성 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              {
                "type": "object",
                "required": [
                  "eventId",
                  "type",
                  "occurredAt",
                  "chatRoomId",
                  "data"
                ],
                "properties": {
                  "eventId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                  "type": {
                    "type": "string",
                    "x-parser-schema-id": "<anonymous-schema-15>"
                  },
                  "occurredAt": {
                    "type": "string",
                    "format": "date-time",
                    "description": "Asia/Seoul offset를 포함한 RFC 3339 시각",
                    "examples": [
                      "2026-11-30T20:00:00+09:00"
                    ],
                    "x-parser-schema-id": "OccurredAt"
                  },
                  "chatRoomId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                  "data": {
                    "type": "object",
                    "x-parser-schema-id": "<anonymous-schema-16>"
                  }
                },
                "x-parser-schema-id": "EventBase"
              },
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "MESSAGE_CREATED",
                    "x-parser-schema-id": "<anonymous-schema-18>"
                  },
                  "data": {
                    "oneOf": [
                      {
                        "allOf": [
                          {
                            "type": "object",
                            "required": [
                              "messageId",
                              "chatRoomId",
                              "senderUserId",
                              "type",
                              "content",
                              "clientMessageId",
                              "sentAt"
                            ],
                            "properties": {
                              "messageId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                              "chatRoomId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                              "senderUserId": {
                                "oneOf": [
                                  "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                                  {
                                    "type": "null",
                                    "x-parser-schema-id": "<anonymous-schema-19>"
                                  }
                                ],
                                "x-parser-schema-id": "NullablePositiveLong"
                              },
                              "type": {
                                "type": "string",
                                "enum": [
                                  "TEXT",
                                  "IMAGE",
                                  "PLACE",
                                  "SYSTEM",
                                  "CARD"
                                ],
                                "x-parser-schema-id": "<anonymous-schema-20>"
                              },
                              "content": {
                                "type": "object",
                                "x-parser-schema-id": "<anonymous-schema-21>"
                              },
                              "clientMessageId": {
                                "oneOf": [
                                  "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
                                  {
                                    "type": "null",
                                    "x-parser-schema-id": "<anonymous-schema-23>"
                                  }
                                ],
                                "x-parser-schema-id": "<anonymous-schema-22>"
                              },
                              "sentAt": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0].properties.occurredAt"
                            },
                            "x-parser-schema-id": "ChatMessageBase"
                          },
                          {
                            "type": "object",
                            "properties": {
                              "type": {
                                "const": "TEXT",
                                "x-parser-schema-id": "<anonymous-schema-25>"
                              },
                              "content": {
                                "type": "object",
                                "additionalProperties": false,
                                "required": [
                                  "text",
                                  "externalTradeDetected"
                                ],
                                "properties": {
                                  "text": {
                                    "type": "string",
                                    "minLength": 1,
                                    "maxLength": 1000,
                                    "x-parser-schema-id": "<anonymous-schema-26>"
                                  },
                                  "externalTradeDetected": {
                                    "type": "boolean",
                                    "x-parser-schema-id": "<anonymous-schema-27>"
                                  }
                                },
                                "x-parser-schema-id": "TextMessageContent"
                              }
                            },
                            "x-parser-schema-id": "<anonymous-schema-24>"
                          }
                        ],
                        "x-parser-schema-id": "TextChatMessage"
                      },
                      {
                        "allOf": [
                          "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[0]",
                          {
                            "type": "object",
                            "properties": {
                              "type": {
                                "const": "IMAGE",
                                "x-parser-schema-id": "<anonymous-schema-29>"
                              },
                              "content": {
                                "type": "object",
                                "additionalProperties": false,
                                "required": [
                                  "imageUrls"
                                ],
                                "properties": {
                                  "imageUrls": {
                                    "type": "array",
                                    "minItems": 1,
                                    "maxItems": 5,
                                    "items": {
                                      "type": "string",
                                      "format": "uri",
                                      "x-parser-schema-id": "<anonymous-schema-31>"
                                    },
                                    "x-parser-schema-id": "<anonymous-schema-30>"
                                  }
                                },
                                "x-parser-schema-id": "ImageMessageContent"
                              }
                            },
                            "x-parser-schema-id": "<anonymous-schema-28>"
                          }
                        ],
                        "x-parser-schema-id": "ImageChatMessage"
                      },
                      {
                        "allOf": [
                          "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[0]",
                          {
                            "type": "object",
                            "properties": {
                              "type": {
                                "const": "PLACE",
                                "x-parser-schema-id": "<anonymous-schema-33>"
                              },
                              "content": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[2].properties.place"
                            },
                            "x-parser-schema-id": "<anonymous-schema-32>"
                          }
                        ],
                        "x-parser-schema-id": "PlaceChatMessage"
                      },
                      {
                        "allOf": [
                          "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[0]",
                          {
                            "type": "object",
                            "properties": {
                              "type": {
                                "const": "SYSTEM",
                                "x-parser-schema-id": "<anonymous-schema-35>"
                              },
                              "content": {
                                "type": "object",
                                "additionalProperties": false,
                                "required": [
                                  "code",
                                  "text",
                                  "link"
                                ],
                                "properties": {
                                  "code": {
                                    "type": "string",
                                    "enum": [
                                      "APPOINTMENT_RESERVED_ELSEWHERE",
                                      "APPOINTMENT_REOPENED",
                                      "PROPOSAL_REJECTED",
                                      "PROPOSAL_AUTO_REJECTED",
                                      "PROPOSAL_EXPIRED",
                                      "APPOINTMENT_CHANGED",
                                      "APPOINTMENT_CHANGE_REJECTED",
                                      "APPOINTMENT_CANCELED",
                                      "ATTACHED_POST_UPDATED",
                                      "NEW_ITEM_UPDATED",
                                      "TARGET_POST_UPDATED",
                                      "TARGET_POST_DELETED",
                                      "OTHER_EXCHANGE_COMPLETED",
                                      "COUNTERPART_LEFT"
                                    ],
                                    "x-parser-schema-id": "SystemMessageCode"
                                  },
                                  "text": {
                                    "type": "string",
                                    "minLength": 1,
                                    "x-parser-schema-id": "<anonymous-schema-36>"
                                  },
                                  "link": {
                                    "oneOf": [
                                      {
                                        "type": "object",
                                        "additionalProperties": false,
                                        "required": [
                                          "type",
                                          "id"
                                        ],
                                        "properties": {
                                          "type": {
                                            "type": "string",
                                            "enum": [
                                              "POST",
                                              "EXCHANGE_ITEM"
                                            ],
                                            "x-parser-schema-id": "<anonymous-schema-38>"
                                          },
                                          "id": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId"
                                        },
                                        "x-parser-schema-id": "SystemMessageLink"
                                      },
                                      {
                                        "type": "null",
                                        "x-parser-schema-id": "<anonymous-schema-39>"
                                      }
                                    ],
                                    "x-parser-schema-id": "<anonymous-schema-37>"
                                  }
                                },
                                "x-parser-schema-id": "SystemMessageContent"
                              }
                            },
                            "x-parser-schema-id": "<anonymous-schema-34>"
                          }
                        ],
                        "x-parser-schema-id": "SystemChatMessage"
                      },
                      {
                        "allOf": [
                          "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[0]",
                          {
                            "type": "object",
                            "properties": {
                              "type": {
                                "const": "CARD",
                                "x-parser-schema-id": "<anonymous-schema-41>"
                              },
                              "content": {
                                "type": "object",
                                "additionalProperties": false,
                                "required": [
                                  "cardType",
                                  "targetId"
                                ],
                                "properties": {
                                  "cardType": {
                                    "type": "string",
                                    "enum": [
                                      "EXCHANGE_ITEMS",
                                      "APPOINTMENT_PROPOSAL",
                                      "APPOINTMENT_CONFIRMED",
                                      "APPOINTMENT_CHANGE",
                                      "CANCELLATION_REQUEST",
                                      "EXCHANGE_CONFIRMATION",
                                      "EXCHANGE_COMPLETED"
                                    ],
                                    "x-parser-schema-id": "CardType"
                                  },
                                  "targetId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId"
                                },
                                "x-parser-schema-id": "CardMessageContent"
                              }
                            },
                            "x-parser-schema-id": "<anonymous-schema-40>"
                          }
                        ],
                        "x-parser-schema-id": "CardChatMessage"
                      }
                    ],
                    "discriminator": "type",
                    "x-parser-schema-id": "ChatMessage"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-17>"
              }
            ],
            "x-parser-schema-id": "MessageCreatedEvent"
          },
          "x-parser-unique-object-id": "messageCreatedEvent"
        },
        "messageUpdatedEvent": {
          "name": "MessageUpdatedEvent",
          "title": "카드·시스템 메시지 상태 변경 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "MESSAGE_UPDATED",
                    "x-parser-schema-id": "<anonymous-schema-43>"
                  },
                  "data": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data"
                },
                "x-parser-schema-id": "<anonymous-schema-42>"
              }
            ],
            "x-parser-schema-id": "MessageUpdatedEvent"
          },
          "x-parser-unique-object-id": "messageUpdatedEvent"
        },
        "readPositionUpdatedEvent": {
          "name": "ReadPositionUpdatedEvent",
          "title": "참여자 읽음 위치 변경 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "READ_POSITION_UPDATED",
                    "x-parser-schema-id": "<anonymous-schema-45>"
                  },
                  "data": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "readerUserId",
                      "lastReadMessageId"
                    ],
                    "properties": {
                      "readerUserId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                      "lastReadMessageId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId"
                    },
                    "x-parser-schema-id": "ReadPositionData"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-44>"
              }
            ],
            "x-parser-schema-id": "ReadPositionUpdatedEvent"
          },
          "x-parser-unique-object-id": "readPositionUpdatedEvent"
        },
        "roomStateUpdatedEvent": {
          "name": "RoomStateUpdatedEvent",
          "title": "채팅방 화면 상태 변경 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "ROOM_STATE_UPDATED",
                    "x-parser-schema-id": "<anonymous-schema-47>"
                  },
                  "data": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "status",
                      "inputDisabledReason",
                      "leaveImpact",
                      "notificationEnabled",
                      "reason"
                    ],
                    "properties": {
                      "status": {
                        "type": "string",
                        "enum": [
                          "OPEN",
                          "READ_ONLY"
                        ],
                        "x-parser-schema-id": "<anonymous-schema-48>"
                      },
                      "inputDisabledReason": {
                        "oneOf": [
                          {
                            "type": "string",
                            "enum": [
                              "OTHER_EXCHANGE_COMPLETED",
                              "COUNTERPART_LEFT",
                              "BLOCKED",
                              "COUNTERPART_WITHDRAWN",
                              "COUNTERPART_RESTRICTED",
                              "MEMBER_RESTRICTED"
                            ],
                            "x-parser-schema-id": "InputDisabledReason"
                          },
                          {
                            "type": "null",
                            "x-parser-schema-id": "<anonymous-schema-50>"
                          }
                        ],
                        "x-parser-schema-id": "<anonymous-schema-49>"
                      },
                      "leaveImpact": {
                        "type": "string",
                        "enum": [
                          "NONE",
                          "UNILATERAL_CANCEL",
                          "UNILATERAL_CANCEL_IMMINENT",
                          "COMPLETE_EXCHANGE"
                        ],
                        "x-parser-schema-id": "<anonymous-schema-51>"
                      },
                      "notificationEnabled": {
                        "type": "boolean",
                        "x-parser-schema-id": "<anonymous-schema-52>"
                      },
                      "reason": {
                        "type": "string",
                        "enum": [
                          "MESSAGE_CREATED",
                          "APPOINTMENT_CHANGED",
                          "EXCHANGE_STATE_CHANGED",
                          "POST_UPDATED",
                          "NOTIFICATION_CHANGED",
                          "PARTICIPANT_STATUS_CHANGED"
                        ],
                        "x-parser-schema-id": "<anonymous-schema-53>"
                      }
                    },
                    "x-parser-schema-id": "RoomStateData"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-46>"
              }
            ],
            "x-parser-schema-id": "RoomStateUpdatedEvent"
          },
          "x-parser-unique-object-id": "roomStateUpdatedEvent"
        },
        "counterpartStatusChangedEvent": {
          "name": "CounterpartStatusChangedEvent",
          "title": "상대 상태 변경 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "COUNTERPART_STATUS_CHANGED",
                    "x-parser-schema-id": "<anonymous-schema-55>"
                  },
                  "data": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "counterpartUserId",
                      "status"
                    ],
                    "properties": {
                      "counterpartUserId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                      "status": {
                        "type": "string",
                        "enum": [
                          "ACTIVE",
                          "LEFT",
                          "WITHDRAWN",
                          "RESTRICTED",
                          "BLOCKED"
                        ],
                        "x-parser-schema-id": "<anonymous-schema-56>"
                      }
                    },
                    "x-parser-schema-id": "CounterpartStatusData"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-54>"
              }
            ],
            "x-parser-schema-id": "CounterpartStatusChangedEvent"
          },
          "x-parser-unique-object-id": "counterpartStatusChangedEvent"
        }
      },
      "x-stomp-command": "SUBSCRIBE",
      "x-implementation-status": "partial",
      "x-implemented-scope": "messageCreatedEvent·messageUpdatedEvent·readPositionUpdatedEvent와 appointmentChanged·exchangeStateChanged·postUpdated·notificationChanged·participantStatusChanged 원인의 roomStateUpdatedEvent, LEFT counterpartStatusChangedEvent 발행 구현",
      "x-user-destination-scope": "principal-all-active-sessions",
      "x-duplicate-subscription-policy": "client-deduplicates-by-event-id",
      "x-parser-unique-object-id": "roomEvents"
    },
    "userChatEvents": {
      "address": "/user/queue/chat-rooms",
      "title": "사용자 채팅 목록 이벤트 구독",
      "description": "목록 행, 목록 제거, 전체 안 읽은 수를 사용자별로 전달한다.",
      "messages": {
        "roomSummaryUpdatedEvent": {
          "name": "RoomSummaryUpdatedEvent",
          "title": "채팅 목록 행 스냅샷 변경 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "ROOM_SUMMARY_UPDATED",
                    "x-parser-schema-id": "<anonymous-schema-58>"
                  },
                  "data": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "chatRoomId",
                      "exchangeId",
                      "counterpart",
                      "post",
                      "badge",
                      "lastMessage",
                      "unreadCount",
                      "notificationEnabled"
                    ],
                    "properties": {
                      "chatRoomId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                      "exchangeId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                      "counterpart": {
                        "type": "object",
                        "additionalProperties": false,
                        "required": [
                          "userId",
                          "nickname",
                          "left"
                        ],
                        "properties": {
                          "userId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                          "nickname": {
                            "type": "string",
                            "x-parser-schema-id": "<anonymous-schema-59>"
                          },
                          "left": {
                            "type": "boolean",
                            "x-parser-schema-id": "<anonymous-schema-60>"
                          }
                        },
                        "x-parser-schema-id": "CounterpartSummary"
                      },
                      "post": {
                        "type": "object",
                        "additionalProperties": false,
                        "required": [
                          "id",
                          "thumbnailUrl",
                          "status"
                        ],
                        "properties": {
                          "id": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                          "thumbnailUrl": {
                            "oneOf": [
                              {
                                "type": "string",
                                "format": "uri",
                                "x-parser-schema-id": "<anonymous-schema-62>"
                              },
                              {
                                "type": "null",
                                "x-parser-schema-id": "<anonymous-schema-63>"
                              }
                            ],
                            "x-parser-schema-id": "<anonymous-schema-61>"
                          },
                          "status": {
                            "type": "string",
                            "enum": [
                              "AVAILABLE",
                              "RESERVED",
                              "COMPLETED",
                              "DELETED"
                            ],
                            "x-parser-schema-id": "<anonymous-schema-64>"
                          }
                        },
                        "x-parser-schema-id": "ChatPostSummary"
                      },
                      "badge": {
                        "oneOf": [
                          {
                            "type": "string",
                            "enum": [
                              "RESERVED",
                              "COMPLETED"
                            ],
                            "x-parser-schema-id": "<anonymous-schema-66>"
                          },
                          {
                            "type": "null",
                            "x-parser-schema-id": "<anonymous-schema-67>"
                          }
                        ],
                        "x-parser-schema-id": "<anonymous-schema-65>"
                      },
                      "lastMessage": {
                        "oneOf": [
                          {
                            "type": "object",
                            "additionalProperties": false,
                            "required": [
                              "messageId",
                              "preview",
                              "sentAt"
                            ],
                            "properties": {
                              "messageId": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
                              "preview": {
                                "type": "string",
                                "x-parser-schema-id": "<anonymous-schema-69>"
                              },
                              "sentAt": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0].properties.occurredAt"
                            },
                            "x-parser-schema-id": "LastMessage"
                          },
                          {
                            "type": "null",
                            "x-parser-schema-id": "<anonymous-schema-70>"
                          }
                        ],
                        "x-parser-schema-id": "<anonymous-schema-68>"
                      },
                      "unreadCount": {
                        "type": "integer",
                        "format": "int32",
                        "minimum": 0,
                        "x-parser-schema-id": "NonNegativeInteger"
                      },
                      "notificationEnabled": {
                        "type": "boolean",
                        "x-parser-schema-id": "<anonymous-schema-71>"
                      }
                    },
                    "x-parser-schema-id": "ChatRoomSummary"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-57>"
              }
            ],
            "x-parser-schema-id": "RoomSummaryUpdatedEvent"
          },
          "x-parser-unique-object-id": "roomSummaryUpdatedEvent"
        },
        "roomRemovedEvent": {
          "name": "RoomRemovedEvent",
          "title": "사용자 채팅 목록 제거 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "ROOM_REMOVED",
                    "x-parser-schema-id": "<anonymous-schema-73>"
                  },
                  "data": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "reason"
                    ],
                    "properties": {
                      "reason": {
                        "type": "string",
                        "enum": [
                          "MEMBER_LEFT",
                          "BLOCKED_COUNTERPART"
                        ],
                        "x-parser-schema-id": "<anonymous-schema-74>"
                      }
                    },
                    "x-parser-schema-id": "RoomRemovedData"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-72>"
              }
            ],
            "x-parser-schema-id": "RoomRemovedEvent"
          },
          "x-parser-unique-object-id": "roomRemovedEvent"
        },
        "totalUnreadCountUpdatedEvent": {
          "name": "TotalUnreadCountUpdatedEvent",
          "title": "전체 안 읽은 수 변경 이벤트",
          "contentType": "application/json",
          "payload": {
            "allOf": [
              "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
              {
                "type": "object",
                "properties": {
                  "type": {
                    "const": "TOTAL_UNREAD_COUNT_UPDATED",
                    "x-parser-schema-id": "<anonymous-schema-76>"
                  },
                  "data": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": [
                      "totalUnreadCount"
                    ],
                    "properties": {
                      "totalUnreadCount": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload.allOf[1].properties.data.properties.unreadCount"
                    },
                    "x-parser-schema-id": "TotalUnreadCountData"
                  }
                },
                "x-parser-schema-id": "<anonymous-schema-75>"
              }
            ],
            "x-parser-schema-id": "TotalUnreadCountUpdatedEvent"
          },
          "x-parser-unique-object-id": "totalUnreadCountUpdatedEvent"
        }
      },
      "x-stomp-command": "SUBSCRIBE",
      "x-implementation-status": "partial",
      "x-implemented-scope": "메시지·읽음·알림 변경·명시적 나가기 원인의 roomSummaryUpdatedEvent·roomRemovedEvent(MEMBER_LEFT)·totalUnreadCountUpdatedEvent 발행 구현",
      "x-user-destination-scope": "principal-all-active-sessions",
      "x-duplicate-subscription-policy": "client-deduplicates-by-event-id",
      "x-parser-unique-object-id": "userChatEvents"
    },
    "chatCommandErrors": {
      "address": "/user/queue/chat-errors",
      "title": "채팅 명령 오류 구독",
      "description": "SEND 명령의 업무 오류를 연결 종료 없이 사용자별로 전달한다.",
      "messages": {
        "chatCommandError": {
          "name": "ChatCommandError",
          "title": "명령별 오류",
          "summary": "연결을 종료하지 않는 SEND 명령 오류",
          "contentType": "application/json",
          "correlationId": {
            "location": "$message.payload#/requestId"
          },
          "payload": {
            "type": "object",
            "additionalProperties": false,
            "required": [
              "requestId",
              "destination",
              "code",
              "status",
              "message",
              "retryable",
              "occurredAt",
              "errors"
            ],
            "properties": {
              "requestId": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
              "destination": {
                "type": "string",
                "pattern": "^/app/chat-rooms/[1-9][0-9]*/(messages|read)$",
                "examples": [
                  "/app/chat-rooms/5/messages"
                ],
                "x-parser-schema-id": "<anonymous-schema-77>"
              },
              "code": {
                "type": "string",
                "description": "명령 종류별 실제 발생 코드는 FE 가이드의 오류 표를 따른다.",
                "enum": [
                  "COMMON_001",
                  "COMMON_002",
                  "COMMON_003",
                  "COMMON_004",
                  "CHAT_001",
                  "CHAT_002",
                  "CHAT_003",
                  "CHAT_004",
                  "CHAT_005",
                  "CHAT_006",
                  "CHAT_007",
                  "CHAT_008",
                  "CHAT_009",
                  "CHAT_010",
                  "CHAT_011",
                  "CHAT_012",
                  "CHAT_013",
                  "INTERNAL_001"
                ],
                "x-parser-schema-id": "ChatCommandErrorCode"
              },
              "status": {
                "type": "integer",
                "format": "int32",
                "minimum": 400,
                "maximum": 599,
                "x-parser-schema-id": "<anonymous-schema-78>"
              },
              "message": {
                "type": "string",
                "x-parser-schema-id": "<anonymous-schema-79>"
              },
              "retryable": {
                "type": "boolean",
                "description": "true여도 같은 clientMessageId/requestId를 사용한다.",
                "x-parser-schema-id": "<anonymous-schema-80>"
              },
              "occurredAt": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0].properties.occurredAt",
              "errors": {
                "type": "array",
                "items": {
                  "type": "object",
                  "additionalProperties": false,
                  "required": [
                    "field",
                    "message"
                  ],
                  "properties": {
                    "field": {
                      "type": "string",
                      "x-parser-schema-id": "<anonymous-schema-82>"
                    },
                    "message": {
                      "type": "string",
                      "x-parser-schema-id": "<anonymous-schema-83>"
                    }
                  },
                  "x-parser-schema-id": "FieldError"
                },
                "x-parser-schema-id": "<anonymous-schema-81>"
              }
            },
            "x-parser-schema-id": "ChatCommandError"
          },
          "x-parser-unique-object-id": "chatCommandError"
        }
      },
      "x-stomp-command": "SUBSCRIBE",
      "x-implementation-status": "implemented",
      "x-user-destination-scope": "principal-all-active-sessions",
      "x-duplicate-subscription-policy": "client-deduplicates-by-event-id",
      "x-parser-unique-object-id": "chatCommandErrors"
    }
  },
  "operations": {
    "receiveChatMessageCommand": {
      "action": "receive",
      "title": "채팅 메시지 전송 명령 수신",
      "summary": "서버가 메시지 저장 명령을 받는다.",
      "description": "Principal 회원이 현재 참여 중이고 전송 가능한 방이어야 한다. 성공 응답은 별도 reply가 아니라\n같은 회원에게도 전달되는 `MESSAGE_CREATED` 이벤트다. STOMP receipt는 업무 성공을 뜻하지 않는다.\n",
      "channel": "$ref:$.channels.chatMessageCommand",
      "messages": [
        "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand"
      ],
      "security": [
        "$ref:$.servers.production.security[0]"
      ],
      "tags": [
        {
          "name": "command"
        }
      ],
      "x-implementation-status": "implemented",
      "x-success-event": "MESSAGE_CREATED",
      "x-parser-unique-object-id": "receiveChatMessageCommand"
    },
    "receiveReadPositionCommand": {
      "action": "receive",
      "title": "읽음 위치 갱신 명령 수신",
      "summary": "서버가 마지막 읽음 메시지 ID를 단조 증가시킨다.",
      "description": "저장된 위치보다 작은 값은 성공으로 처리하되 기존 위치를 유지하며 이벤트를 발행하지 않는다.",
      "channel": "$ref:$.channels.readPositionCommand",
      "messages": [
        "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand"
      ],
      "security": [
        "$ref:$.servers.production.security[0]"
      ],
      "tags": [
        {
          "name": "command"
        }
      ],
      "x-implementation-status": "implemented",
      "x-success-event": "READ_POSITION_UPDATED",
      "x-parser-unique-object-id": "receiveReadPositionCommand"
    },
    "sendRoomEvents": {
      "action": "send",
      "title": "채팅방 이벤트 전송",
      "summary": "서버가 참여자별 채팅방 이벤트를 보낸다.",
      "channel": "$ref:$.channels.roomEvents",
      "messages": [
        "$ref:$.channels.roomEvents.messages.messageCreatedEvent",
        "$ref:$.channels.roomEvents.messages.messageUpdatedEvent",
        "$ref:$.channels.roomEvents.messages.readPositionUpdatedEvent",
        "$ref:$.channels.roomEvents.messages.roomStateUpdatedEvent",
        "$ref:$.channels.roomEvents.messages.counterpartStatusChangedEvent"
      ],
      "security": [
        "$ref:$.servers.production.security[0]"
      ],
      "tags": [
        {
          "name": "room-event"
        }
      ],
      "x-implementation-status": "partial",
      "x-implemented-scope": "messageCreatedEvent·messageUpdatedEvent·readPositionUpdatedEvent와 appointmentChanged·exchangeStateChanged·postUpdated·notificationChanged·participantStatusChanged 원인의 roomStateUpdatedEvent, LEFT counterpartStatusChangedEvent가 저장 트랜잭션 커밋 뒤 발행됨",
      "x-user-destination-scope": "principal-all-active-sessions",
      "x-duplicate-subscription-policy": "client-deduplicates-by-event-id",
      "x-parser-unique-object-id": "sendRoomEvents"
    },
    "sendUserChatEvents": {
      "action": "send",
      "title": "사용자 채팅 목록 이벤트 전송",
      "summary": "서버가 사용자별 목록 스냅샷과 전체 안 읽은 수를 보낸다.",
      "channel": "$ref:$.channels.userChatEvents",
      "messages": [
        "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent",
        "$ref:$.channels.userChatEvents.messages.roomRemovedEvent",
        "$ref:$.channels.userChatEvents.messages.totalUnreadCountUpdatedEvent"
      ],
      "security": [
        "$ref:$.servers.production.security[0]"
      ],
      "tags": [
        {
          "name": "user-event"
        }
      ],
      "x-implementation-status": "partial",
      "x-implemented-scope": "메시지·읽음·알림 변경·명시적 나가기 원인의 roomSummaryUpdatedEvent·roomRemovedEvent(MEMBER_LEFT)·totalUnreadCountUpdatedEvent 발행 구현",
      "x-user-destination-scope": "principal-all-active-sessions",
      "x-duplicate-subscription-policy": "client-deduplicates-by-event-id",
      "x-parser-unique-object-id": "sendUserChatEvents"
    },
    "sendChatCommandErrors": {
      "action": "send",
      "title": "채팅 명령 오류 전송",
      "summary": "서버가 requestId와 연결된 업무 오류를 보내고 transport는 유지한다.",
      "channel": "$ref:$.channels.chatCommandErrors",
      "messages": [
        "$ref:$.channels.chatCommandErrors.messages.chatCommandError"
      ],
      "security": [
        "$ref:$.servers.production.security[0]"
      ],
      "tags": [
        {
          "name": "command"
        }
      ],
      "x-implementation-status": "implemented",
      "x-user-destination-scope": "principal-all-active-sessions",
      "x-duplicate-subscription-policy": "client-deduplicates-by-event-id",
      "x-parser-unique-object-id": "sendChatCommandErrors"
    }
  },
  "components": {
    "securitySchemes": {
      "stompBearerAuth": "$ref:$.servers.production.security[0]"
    },
    "parameters": {
      "chatRoomId": "$ref:$.channels.chatMessageCommand.parameters.chatRoomId"
    },
    "messages": {
      "SendChatMessageCommand": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand",
      "UpdateReadPositionCommand": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand",
      "MessageCreatedEvent": "$ref:$.channels.roomEvents.messages.messageCreatedEvent",
      "MessageUpdatedEvent": "$ref:$.channels.roomEvents.messages.messageUpdatedEvent",
      "ReadPositionUpdatedEvent": "$ref:$.channels.roomEvents.messages.readPositionUpdatedEvent",
      "RoomStateUpdatedEvent": "$ref:$.channels.roomEvents.messages.roomStateUpdatedEvent",
      "CounterpartStatusChangedEvent": "$ref:$.channels.roomEvents.messages.counterpartStatusChangedEvent",
      "RoomSummaryUpdatedEvent": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent",
      "RoomRemovedEvent": "$ref:$.channels.userChatEvents.messages.roomRemovedEvent",
      "TotalUnreadCountUpdatedEvent": "$ref:$.channels.userChatEvents.messages.totalUnreadCountUpdatedEvent",
      "ChatCommandError": "$ref:$.channels.chatCommandErrors.messages.chatCommandError",
      "StompErrorFrame": {
        "name": "StompErrorFrame",
        "title": "연결 종료 STOMP ERROR frame",
        "summary": "CONNECT 또는 SUBSCRIBE 실패 시 전송한 뒤 transport를 종료한다.",
        "contentType": "application/json",
        "headers": {
          "type": "object",
          "required": [
            "code",
            "status",
            "message",
            "content-type"
          ],
          "properties": {
            "code": {
              "type": "string",
              "enum": [
                "AUTH_001",
                "AUTH_002",
                "AUTH_003",
                "MEMBER_003",
                "MEMBER_201",
                "COMMON_001",
                "CHAT_001",
                "CHAT_002",
                "INTERNAL_001"
              ],
              "x-parser-schema-id": "StompConnectionErrorCode"
            },
            "status": {
              "type": "string",
              "pattern": "^[45][0-9]{2}$",
              "x-parser-schema-id": "<anonymous-schema-84>"
            },
            "message": {
              "type": "string",
              "x-parser-schema-id": "<anonymous-schema-85>"
            },
            "content-type": {
              "const": "application/json",
              "x-parser-schema-id": "<anonymous-schema-86>"
            }
          },
          "x-parser-schema-id": "StompErrorHeaders"
        },
        "payload": {
          "type": "object",
          "additionalProperties": false,
          "required": [
            "code",
            "message"
          ],
          "properties": {
            "code": "$ref:$.components.messages.StompErrorFrame.headers.properties.code",
            "message": {
              "type": "string",
              "x-parser-schema-id": "<anonymous-schema-87>"
            }
          },
          "x-parser-schema-id": "StompErrorBody"
        },
        "x-stomp-command": "ERROR",
        "x-implementation-status": "implemented",
        "x-parser-unique-object-id": "StompErrorFrame"
      }
    },
    "schemas": {
      "PositiveLong": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload.properties.lastReadMessageId",
      "NonNegativeInteger": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload.allOf[1].properties.data.properties.unreadCount",
      "UuidV7": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0].properties.requestId",
      "OccurredAt": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0].properties.occurredAt",
      "NullablePositiveLong": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[0].properties.senderUserId",
      "NullableString": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[2].properties.place.properties.address",
      "SendChatMessageCommand": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload",
      "SendTextMessageCommand": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[0]",
      "SendImageMessageCommand": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[1]",
      "SendPlaceMessageCommand": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[2]",
      "Place": "$ref:$.channels.chatMessageCommand.messages.sendChatMessageCommand.payload.oneOf[2].properties.place",
      "UpdateReadPositionCommand": "$ref:$.channels.readPositionCommand.messages.updateReadPositionCommand.payload",
      "EventBase": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[0]",
      "MessageCreatedEvent": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload",
      "MessageUpdatedEvent": "$ref:$.channels.roomEvents.messages.messageUpdatedEvent.payload",
      "ReadPositionUpdatedEvent": "$ref:$.channels.roomEvents.messages.readPositionUpdatedEvent.payload",
      "RoomStateUpdatedEvent": "$ref:$.channels.roomEvents.messages.roomStateUpdatedEvent.payload",
      "CounterpartStatusChangedEvent": "$ref:$.channels.roomEvents.messages.counterpartStatusChangedEvent.payload",
      "RoomSummaryUpdatedEvent": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload",
      "RoomRemovedEvent": "$ref:$.channels.userChatEvents.messages.roomRemovedEvent.payload",
      "TotalUnreadCountUpdatedEvent": "$ref:$.channels.userChatEvents.messages.totalUnreadCountUpdatedEvent.payload",
      "ChatMessage": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data",
      "ChatMessageBase": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[0]",
      "TextChatMessage": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0]",
      "ImageChatMessage": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[1]",
      "PlaceChatMessage": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[2]",
      "SystemChatMessage": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[3]",
      "CardChatMessage": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[4]",
      "TextMessageContent": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[0].allOf[1].properties.content",
      "ImageMessageContent": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[1].allOf[1].properties.content",
      "SystemMessageContent": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[3].allOf[1].properties.content",
      "SystemMessageLink": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[3].allOf[1].properties.content.properties.link.oneOf[0]",
      "CardMessageContent": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[4].allOf[1].properties.content",
      "CardType": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[4].allOf[1].properties.content.properties.cardType",
      "SystemMessageCode": "$ref:$.channels.roomEvents.messages.messageCreatedEvent.payload.allOf[1].properties.data.oneOf[3].allOf[1].properties.content.properties.code",
      "ReadPositionData": "$ref:$.channels.roomEvents.messages.readPositionUpdatedEvent.payload.allOf[1].properties.data",
      "RoomStateData": "$ref:$.channels.roomEvents.messages.roomStateUpdatedEvent.payload.allOf[1].properties.data",
      "InputDisabledReason": "$ref:$.channels.roomEvents.messages.roomStateUpdatedEvent.payload.allOf[1].properties.data.properties.inputDisabledReason.oneOf[0]",
      "CounterpartStatusData": "$ref:$.channels.roomEvents.messages.counterpartStatusChangedEvent.payload.allOf[1].properties.data",
      "ChatRoomSummary": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload.allOf[1].properties.data",
      "CounterpartSummary": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload.allOf[1].properties.data.properties.counterpart",
      "ChatPostSummary": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload.allOf[1].properties.data.properties.post",
      "LastMessage": "$ref:$.channels.userChatEvents.messages.roomSummaryUpdatedEvent.payload.allOf[1].properties.data.properties.lastMessage.oneOf[0]",
      "RoomRemovedData": "$ref:$.channels.userChatEvents.messages.roomRemovedEvent.payload.allOf[1].properties.data",
      "TotalUnreadCountData": "$ref:$.channels.userChatEvents.messages.totalUnreadCountUpdatedEvent.payload.allOf[1].properties.data",
      "ChatCommandError": "$ref:$.channels.chatCommandErrors.messages.chatCommandError.payload",
      "FieldError": "$ref:$.channels.chatCommandErrors.messages.chatCommandError.payload.properties.errors.items",
      "ChatCommandErrorCode": "$ref:$.channels.chatCommandErrors.messages.chatCommandError.payload.properties.code",
      "StompConnectionErrorCode": "$ref:$.components.messages.StompErrorFrame.headers.properties.code",
      "StompErrorHeaders": "$ref:$.components.messages.StompErrorFrame.headers",
      "StompErrorBody": "$ref:$.components.messages.StompErrorFrame.payload"
    }
  },
  "x-parser-spec-parsed": true,
  "x-parser-api-version": 3,
  "x-parser-spec-stringified": true
};
    const config = {"show":{"sidebar":true},"sidebar":{"showOperations":"byDefault"}};
    const appRoot = document.getElementById('root');
    AsyncApiStandalone.render(
        { schema, config, }, appRoot
    );
  