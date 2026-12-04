"use client";
import { createContext, useContext, useEffect, useState } from "react";
import { getCurrentUser, login as signIn, logout as signOut, register as createAccount } from "../lib/api";
import type { LoginRequest, RegisterRequest, UserResponse } from "../types";
interface Session {
  user: UserResponse | null; isAuthenticated: boolean; isLoading: boolean;
  login: (input: LoginRequest) => Promise<void>; logout: () => Promise<void>;
  register: (input: RegisterRequest) => Promise<void>; refreshProfile: () => Promise<void>;
}
const Context = createContext<Session | null>(null);
export function AuthProvider({children}: {children: React.ReactNode}) {
  const [user,setUser] = useState<UserResponse | null>(null);
  const [isLoading,setLoading] = useState(true);
  useEffect(() => {
    let active = true;
    getCurrentUser().then(result => { if(active) setUser(result); }).catch(() => {}).finally(() => { if(active) setLoading(false); });
    return () => { active = false; };
  }, []);
  async function refreshProfile() { setUser(await getCurrentUser()); }
  async function login(input: LoginRequest) { await signIn(input); await refreshProfile(); }
  async function register(input: RegisterRequest) { await createAccount(input); await login(input); }
  async function logout() { await signOut(); setUser(null); }
  return <Context.Provider value={{user,isAuthenticated:!!user,isLoading,login,register,logout,refreshProfile}}>{children}</Context.Provider>;
}
export function useAuth() {
  const value = useContext(Context);
  if (!value) throw new Error("Session provider is missing.");
  return value;
}
