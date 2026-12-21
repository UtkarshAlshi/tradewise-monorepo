"use client";

import { useEffect } from "react";
import { useQueryClient } from "@tanstack/react-query";
import type { StompSubscription } from "@stomp/stompjs";
import { createStompClient } from "@/lib/realtime/stomp-client";
import { useAuthStore } from "@/store/auth-store";
import { useLivePricesStore } from "@/store/live-prices-store";
import { useUiStore } from "@/store/ui-store";
import type { NotificationItem } from "@/types/notification";

/**
 * One STOMP connection for the whole signed-in app. It receives the user's alerts and
 * streams prices for whatever symbols mounted components currently watch.
 */
export function RealtimeProvider({ children }: { children: React.ReactNode }) {
  const token = useAuthStore((state) => state.token);
  const queryClient = useQueryClient();

  useEffect(() => {
    if (!token) return;

    const store = useLivePricesStore;
    const client = createStompClient(token);
    const priceSubscriptions = new Map<string, StompSubscription>();

    const syncPriceSubscriptions = () => {
      if (!client.connected) return;
      const wanted = new Set(Object.keys(store.getState().watchers));
      priceSubscriptions.forEach((subscription, symbol) => {
        if (!wanted.has(symbol)) {
          subscription.unsubscribe();
          priceSubscriptions.delete(symbol);
        }
      });
      wanted.forEach((symbol) => {
        if (priceSubscriptions.has(symbol)) return;
        priceSubscriptions.set(
          symbol,
          client.subscribe(`/topic/prices/${symbol}`, (message) => {
            try {
              const payload = JSON.parse(message.body) as { symbol?: string; price?: number | string };
              const price = Number(payload.price);
              if (Number.isFinite(price)) store.getState().setPrice(symbol, price);
            } catch {
              // Ignore malformed frames.
            }
          }),
        );
      });
    };

    client.onConnect = () => {
      store.getState().setStatus("connected");
      // Subscriptions do not survive a reconnect.
      priceSubscriptions.clear();
      client.subscribe("/user/queue/notifications", (message) => {
        try {
          const item = JSON.parse(message.body) as NotificationItem;
          useUiStore.getState().showToast(item);
        } catch {
          // Still refresh below.
        }
        queryClient.invalidateQueries({ queryKey: ["notifications"] });
        queryClient.invalidateQueries({ queryKey: ["monitors"] });
        queryClient.invalidateQueries({ queryKey: ["dashboard"] });
      });
      syncPriceSubscriptions();
    };
    client.onWebSocketClose = () => store.getState().setStatus("disconnected");
    client.onStompError = () => store.getState().setStatus("disconnected");

    store.getState().setStatus("connecting");
    client.activate();
    const unsubscribeStore = store.subscribe((state, previous) => {
      if (state.watchers !== previous.watchers) syncPriceSubscriptions();
    });

    return () => {
      unsubscribeStore();
      priceSubscriptions.clear();
      void client.deactivate();
      store.getState().reset();
    };
  }, [token, queryClient]);

  return <>{children}</>;
}
