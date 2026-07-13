"use client";

import { Badge } from "@/components/ui/badge";
import type { LeaveStatus } from "./leave-api";

const statusConfig: Record<
  LeaveStatus,
  { label: string; variant: "default" | "secondary" | "destructive" | "outline" }
> = {
  PENDING: { label: "申請中", variant: "default" },
  APPROVED: { label: "承認済", variant: "secondary" },
  REJECTED: { label: "却下", variant: "destructive" },
  CANCELLED: { label: "取消済", variant: "outline" },
};

interface LeaveStatusBadgeProps {
  status: LeaveStatus;
}

export function LeaveStatusBadge({ status }: LeaveStatusBadgeProps) {
  const config = statusConfig[status];
  return <Badge variant={config.variant}>{config.label}</Badge>;
}
