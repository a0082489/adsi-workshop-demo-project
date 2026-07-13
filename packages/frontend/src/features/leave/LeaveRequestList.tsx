"use client";

import { Button } from "@/components/ui/button";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { LeaveStatusBadge } from "./LeaveStatusBadge";
import type { LeaveType } from "./leave-api";
import { useCancelLeave, useLeaves } from "./useLeaves";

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

export function LeaveRequestList() {
  const { data: leaves, isLoading } = useLeaves();
  const cancelMutation = useCancelLeave();

  if (isLoading) {
    return <div>読み込み中...</div>;
  }

  if (!leaves || leaves.length === 0) {
    return <div className="text-muted-foreground">有給申請はありません</div>;
  }

  return (
    <Table>
      <TableHeader>
        <TableRow>
          <TableHead>期間</TableHead>
          <TableHead>種別</TableHead>
          <TableHead>日数</TableHead>
          <TableHead>理由</TableHead>
          <TableHead>状態</TableHead>
          <TableHead>操作</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {leaves.map((leave) => (
          <TableRow key={leave.id}>
            <TableCell>{formatDateRange(leave.startDate, leave.endDate)}</TableCell>
            <TableCell>{leaveTypeLabel[leave.leaveType]}</TableCell>
            <TableCell>{leave.leaveDays}</TableCell>
            <TableCell className="max-w-[200px] truncate">{leave.reason}</TableCell>
            <TableCell>
              <LeaveStatusBadge status={leave.status} />
            </TableCell>
            <TableCell>
              {leave.status === "APPROVED" && (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => cancelMutation.mutate({ id: leave.id, version: leave.version })}
                  disabled={cancelMutation.isPending}
                >
                  取消
                </Button>
              )}
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}
