import { apiClient } from "@/lib/api-client";

export type LeaveType = "FULL_DAY" | "AM_HALF" | "PM_HALF";
export type LeaveStatus = "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";

export interface LeaveResponse {
  id: string;
  requesterId: string;
  requesterName: string;
  approverId: string | null;
  approverName: string | null;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  reason: string;
  status: LeaveStatus;
  leaveDays: number;
  rejectReason: string | null;
  version: number;
  createdAt: string;
}

export interface PendingLeaveResponse {
  id: string;
  requesterId: string;
  requesterName: string;
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  reason: string;
  leaveDays: number;
  version: number;
  createdAt: string;
}

export interface LeaveBalanceResponse {
  totalRemaining: number;
  balances: {
    fiscalYear: number;
    grantedDays: number;
    usedDays: number;
    remainingDays: number;
    grantDate: string;
    expiryDate: string;
  }[];
}

export interface LeaveCreateRequest {
  startDate: string;
  endDate: string;
  leaveType: LeaveType;
  reason: string;
}

export function createLeave(
  requesterId: string,
  request: LeaveCreateRequest,
): Promise<LeaveResponse> {
  return apiClient.post<LeaveResponse>(`/api/leaves?requesterId=${requesterId}`, request);
}

export function fetchLeaves(requesterId: string, status?: LeaveStatus): Promise<LeaveResponse[]> {
  const params = new URLSearchParams({ requesterId });
  if (status) {
    params.set("status", status);
  }
  return apiClient.get<LeaveResponse[]>(`/api/leaves?${params.toString()}`);
}

export function fetchLeaveBalance(employeeId: string): Promise<LeaveBalanceResponse> {
  return apiClient.get<LeaveBalanceResponse>(`/api/leaves/balance?employeeId=${employeeId}`);
}

export function cancelLeave(
  id: string,
  requesterId: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(
    `/api/leaves/${id}/cancel?requesterId=${requesterId}&version=${version}`,
  );
}

export function fetchPendingLeaves(managerId: string): Promise<PendingLeaveResponse[]> {
  return apiClient.get<PendingLeaveResponse[]>(`/api/leaves/pending?managerId=${managerId}`);
}

export function approveLeave(
  id: string,
  approverId: string,
  version: number,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(
    `/api/leaves/${id}/approve?approverId=${approverId}&version=${version}`,
  );
}

export function rejectLeave(
  id: string,
  approverId: string,
  reason: string,
): Promise<LeaveResponse> {
  return apiClient.patch<LeaveResponse>(`/api/leaves/${id}/reject?approverId=${approverId}`, {
    reason,
  });
}
