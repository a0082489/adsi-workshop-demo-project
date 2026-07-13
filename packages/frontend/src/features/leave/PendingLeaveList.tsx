"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import type { LeaveType } from "./leave-api";
import { useApproveLeave, usePendingLeaves, useRejectLeave } from "./useLeaves";

const leaveTypeLabel: Record<LeaveType, string> = {
  FULL_DAY: "全日",
  AM_HALF: "午前半休",
  PM_HALF: "午後半休",
};

function formatDateRange(startDate: string, endDate: string): string {
  const start = startDate.slice(5).replace("-", "/");
  const end = endDate.slice(5).replace("-", "/");
  return start === end ? start : `${start}〜${end}`;
}

export function PendingLeaveList() {
  const { data: pendingLeaves, isLoading } = usePendingLeaves();
  const approveMutation = useApproveLeave();
  const rejectMutation = useRejectLeave();
  const [rejectingId, setRejectingId] = useState<string | null>(null);
  const [rejectReason, setRejectReason] = useState("");

  if (isLoading) {
    return <div>読み込み中...</div>;
  }

  if (!pendingLeaves || pendingLeaves.length === 0) {
    return <div className="text-muted-foreground">承認待ちの有給申請はありません</div>;
  }

  return (
    <Table>
      <TableHeader>
        <TableRow>
          <TableHead>申請者</TableHead>
          <TableHead>期間</TableHead>
          <TableHead>種別</TableHead>
          <TableHead>日数</TableHead>
          <TableHead>理由</TableHead>
          <TableHead>操作</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {pendingLeaves.map((leave) => (
          <TableRow key={leave.id}>
            <TableCell>{leave.requesterName}</TableCell>
            <TableCell>{formatDateRange(leave.startDate, leave.endDate)}</TableCell>
            <TableCell>{leaveTypeLabel[leave.leaveType]}</TableCell>
            <TableCell>{leave.leaveDays}</TableCell>
            <TableCell className="max-w-[200px] truncate">{leave.reason}</TableCell>
            <TableCell>
              {rejectingId === leave.id ? (
                <div className="flex gap-2 items-center">
                  <Input
                    placeholder="却下理由"
                    value={rejectReason}
                    onChange={(e) => setRejectReason(e.target.value)}
                    className="h-8 w-40"
                  />
                  <Button
                    size="sm"
                    variant="destructive"
                    disabled={!rejectReason.trim() || rejectMutation.isPending}
                    onClick={() => {
                      rejectMutation.mutate(
                        { id: leave.id, reason: rejectReason.trim() },
                        {
                          onSuccess: () => {
                            setRejectingId(null);
                            setRejectReason("");
                          },
                        },
                      );
                    }}
                  >
                    確定
                  </Button>
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setRejectingId(null);
                      setRejectReason("");
                    }}
                  >
                    戻る
                  </Button>
                </div>
              ) : (
                <div className="flex gap-2">
                  <Button
                    size="sm"
                    onClick={() => approveMutation.mutate({ id: leave.id, version: leave.version })}
                    disabled={approveMutation.isPending}
                  >
                    承認
                  </Button>
                  <Button size="sm" variant="destructive" onClick={() => setRejectingId(leave.id)}>
                    却下
                  </Button>
                </div>
              )}
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}
