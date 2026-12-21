"use client";

import { create } from "zustand";
import type { NotificationItem } from "@/types/notification";

type UiState = {
  notificationsOpen: boolean;
  mobileNavOpen: boolean;
  /** Most recent realtime alert, shown as a toast until dismissed. */
  toast: NotificationItem | null;
  setNotificationsOpen: (value: boolean) => void;
  setMobileNavOpen: (value: boolean) => void;
  showToast: (item: NotificationItem) => void;
  dismissToast: () => void;
};

export const useUiStore = create<UiState>((set) => ({
  notificationsOpen: false,
  mobileNavOpen: false,
  toast: null,
  setNotificationsOpen: (notificationsOpen) => set({ notificationsOpen }),
  setMobileNavOpen: (mobileNavOpen) => set({ mobileNavOpen }),
  showToast: (toast) => set({ toast }),
  dismissToast: () => set({ toast: null }),
}));
