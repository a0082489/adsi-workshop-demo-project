import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderHook, waitFor } from "@testing-library/react";
import { createElement, type ReactNode } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useLogout } from "./useAuth";

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: vi.fn() }),
}));

vi.mock("@/lib/api-client", () => ({
  withBasePath: (path: string) => path,
}));

vi.mock("./auth-api", () => ({
  fetchCurrentUser: vi.fn(),
  login: vi.fn(),
  logout: vi.fn(),
}));

import { logout } from "./auth-api";

function createWrapper() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return ({ children }: { children: ReactNode }) =>
    createElement(QueryClientProvider, { client: queryClient }, children);
}

describe("useLogout", () => {
  let locationHref: string;

  beforeEach(() => {
    vi.clearAllMocks();
    locationHref = "http://localhost:3000/";
    Object.defineProperty(window, "location", {
      value: { href: locationHref },
      writable: true,
      configurable: true,
    });
  });

  it("ログアウト成功時に window.location.href で /login に遷移する", async () => {
    vi.mocked(logout).mockResolvedValue(undefined);

    const { result } = renderHook(() => useLogout(), { wrapper: createWrapper() });

    result.current.mutate();

    await waitFor(() => {
      expect(window.location.href).toBe("/login");
    });
  });

  it("ログアウト成功時に queryClient がクリアされる", async () => {
    vi.mocked(logout).mockResolvedValue(undefined);

    const queryClient = new QueryClient({
      defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
    });
    queryClient.setQueryData(["auth", "me"], { id: "1", name: "Test" });

    const wrapper = ({ children }: { children: ReactNode }) =>
      createElement(QueryClientProvider, { client: queryClient }, children);

    const { result } = renderHook(() => useLogout(), { wrapper });

    result.current.mutate();

    await waitFor(() => {
      expect(queryClient.getQueryData(["auth", "me"])).toBeUndefined();
    });
  });

  it("ログアウト API 失敗時に画面遷移しない", async () => {
    vi.mocked(logout).mockRejectedValue(new Error("Network error"));

    const { result } = renderHook(() => useLogout(), { wrapper: createWrapper() });

    result.current.mutate();

    await waitFor(() => {
      expect(result.current.isError).toBe(true);
    });

    expect(window.location.href).toBe("http://localhost:3000/");
  });
});
