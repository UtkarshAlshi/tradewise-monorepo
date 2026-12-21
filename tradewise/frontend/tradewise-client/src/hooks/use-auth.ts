"use client";

import { useRouter } from "next/navigation";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { loginUser, registerUser, type Credentials } from "@/lib/api/auth";
import { useAuthStore } from "@/store/auth-store";

function normalize(credentials: Credentials): Credentials {
  return { email: credentials.email.trim().toLowerCase(), password: credentials.password };
}

export function useAuthActions() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const setSession = useAuthStore((state) => state.setSession);

  const startSession = async (credentials: Credentials) => {
    const data = await loginUser(credentials);
    // Never show the previous user's cached data to the next one.
    queryClient.clear();
    setSession(data.token, data.user);
    router.replace("/dashboard");
    return data;
  };

  const loginMutation = useMutation({
    mutationFn: (credentials: Credentials) => startSession(normalize(credentials)),
  });

  const registerMutation = useMutation({
    mutationFn: async (credentials: Credentials) => {
      const normalized = normalize(credentials);
      await registerUser(normalized);
      return startSession(normalized);
    },
  });

  return { loginMutation, registerMutation };
}

export function useLogout() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const clearSession = useAuthStore((state) => state.clearSession);

  return () => {
    clearSession();
    queryClient.clear();
    router.replace("/login");
  };
}
