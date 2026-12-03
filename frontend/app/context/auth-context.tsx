"use client";

import React, { createContext, useContext, useEffect, useState, useCallback } from "react";
import { UserResponse, LoginRequest, RegisterRequest } from "../types";
import { ApiError, getCurrentUser, login as apiLogin, logout as apiLogout, register as apiRegister, tokenStorage } from "../lib/api";

interface AuthContextType {
  user: UserResponse | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: LoginRequest) => Promise<void>;
  register: (data: RegisterRequest) => Promise<void>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);

  const fetchProfile = useCallback(() => {
    const token = tokenStorage.getAccessToken();
    const pending = token ? getCurrentUser() : Promise.resolve(null);
    return pending.then((profile) => {
      if (token === tokenStorage.getAccessToken()) setUser(profile);
    }).catch((error: unknown) => {
      if (token === tokenStorage.getAccessToken() && error instanceof ApiError && error.status === 401) {
        tokenStorage.clearTokens();
        setUser(null);
      }
      throw error;
    }).finally(() => setIsLoading(false));
  }, []);

  useEffect(() => {
    // An offline startup can be retried with the existing session.
    void fetchProfile().catch(() => {});
  }, [fetchProfile]);

  const handleLogin = async (credentials: LoginRequest) => {
    setIsLoading(true);
    try {
      await apiLogin(credentials);
      await fetchProfile();
    } finally {
      setIsLoading(false);
    }
  };

  const handleRegister = async (data: RegisterRequest) => {
    setIsLoading(true);
    try {
      await apiRegister(data);
      // Automatically log in after registration
      await apiLogin({ email: data.email, password: data.password });
      await fetchProfile();
    } finally {
      setIsLoading(false);
    }
  };

  const handleLogout = async () => {
    setIsLoading(true);
    try {
      await apiLogout();
      setUser(null);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: !!user,
        isLoading,
        login: handleLogin,
        register: handleRegister,
        logout: handleLogout,
        refreshProfile: fetchProfile,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider");
  }
  return context;
}
