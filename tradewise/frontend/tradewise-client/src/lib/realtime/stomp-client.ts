"use client";

import { Client } from "@stomp/stompjs";
import SockJS from "sockjs-client";

const WS_BASE_URL = process.env.NEXT_PUBLIC_WS_BASE_URL ?? process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8000";

/**
 * SockJS cannot send an Authorization header, so the JWT travels as a query parameter;
 * the gateway validates it and forwards the user identity to the notification service.
 */
export function createStompClient(token: string) {
  return new Client({
    webSocketFactory: () => new SockJS(`${WS_BASE_URL}/ws?token=${encodeURIComponent(token)}`),
    reconnectDelay: 5000,
    heartbeatIncoming: 20000,
    heartbeatOutgoing: 20000,
    debug: () => undefined,
  });
}
