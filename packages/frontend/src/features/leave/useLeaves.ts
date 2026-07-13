"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "@/components/Toast";
import { useAuth } from "@/features/auth/useAuth";
import {
  approveLeave,
  cancelLeave,
  createLeave,
  fetchLeaveBalance,
  fetchLeaves,
  fetchPendingLeaves,
  type LeaveCreateRequest,
  type LeaveStatus,
  rejectLeave,
} from "./leave-api";

const LEAVES_KEY = ["leaves"] as const;
const BALANCE_KEY = ["leaves", "balance"] as const;
const PENDING_LEAVES_KEY = ["leaves", "pending"] as const;

export function useLeaves(status?: LeaveStatus) {
  const { user } = useAuth();
  const requesterId = user?.id;

  return useQuery({
    queryKey: [...LEAVES_KEY, requesterId, status],
    queryFn: () => fetchLeaves(requesterId!, status),
    enabled: !!requesterId,
  });
}

export function useLeaveBalance() {
  const { user } = useAuth();

  return useQuery({
    queryKey: [...BALANCE_KEY, user?.id],
    queryFn: () => fetchLeaveBalance(user!.id),
    enabled: !!user?.id,
  });
}

export function useCreateLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (request: LeaveCreateRequest) => createLeave(user!.id, request),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("有給申請を送信しました");
    },
    onError: () => {
      toast.error("有給申請の送信に失敗しました");
    },
  });
}

export function useCancelLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      cancelLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: BALANCE_KEY });
      toast.success("有給申請を取り消しました");
    },
    onError: () => {
      toast.error("取り消しに失敗しました");
    },
  });
}

export function usePendingLeaves() {
  const { user } = useAuth();

  return useQuery({
    queryKey: [...PENDING_LEAVES_KEY, user?.id],
    queryFn: () => fetchPendingLeaves(user!.id),
    enabled: !!user?.isManager,
  });
}

export function useApproveLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, version }: { id: string; version: number }) =>
      approveLeave(id, user!.id, version),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PENDING_LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      toast.success("有給申請を承認しました");
    },
    onError: () => {
      toast.error("承認に失敗しました");
    },
  });
}

export function useRejectLeave() {
  const { user } = useAuth();
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ id, reason }: { id: string; reason: string }) =>
      rejectLeave(id, user!.id, reason),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: PENDING_LEAVES_KEY });
      queryClient.invalidateQueries({ queryKey: LEAVES_KEY });
      toast.success("有給申請を却下しました");
    },
    onError: () => {
      toast.error("却下に失敗しました");
    },
  });
}
