import { createContext, useContext, useEffect, useState, useCallback, type ReactNode } from "react";
import { api, setAccessToken, registerAuthLostHandler } from "@/lib/apiClient";
import type { Me, TokenResponse } from "@/types/api";

interface AuthContextValue {
  user: Me | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<Me>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);

  const loadUser = useCallback(async () => {
    try {
      const me = await api.get<Me>("/auth/me");
      setUser(me);
    } catch {
      setUser(null);
    }
  }, []);

  // Session bootstrap: try a silent refresh (HttpOnly cookie). If it succeeds we
  // have an access token in memory and can load the principal; otherwise anonymous.
  useEffect(() => {
    (async () => {
      try {
        const tokens = await api.post<TokenResponse>("/auth/refresh", undefined, { auth: false });
        setAccessToken(tokens.accessToken);
        await loadUser();
      } catch {
        setAccessToken(null);
      } finally {
        setLoading(false);
      }
    })();
  }, [loadUser]);

  // When the API client exhausts its refresh attempt, drop the session.
  useEffect(() => {
    registerAuthLostHandler(() => {
      setAccessToken(null);
      setUser(null);
    });
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    const tokens = await api.post<TokenResponse>("/auth/login", { email, password }, { auth: false });
    setAccessToken(tokens.accessToken);
    const me = await api.get<Me>("/auth/me");
    setUser(me);
    return me;
  }, []);

  const logout = useCallback(async () => {
    try {
      await api.post("/auth/logout");
    } finally {
      setAccessToken(null);
      setUser(null);
    }
  }, []);

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, refreshUser: loadUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
}
