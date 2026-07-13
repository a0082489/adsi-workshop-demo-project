"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import type { LeaveType } from "./leave-api";
import { useCreateLeave, useLeaveBalance } from "./useLeaves";

function countWeekdays(startDate: string, endDate: string): number {
  const start = new Date(startDate);
  const end = new Date(endDate);
  let count = 0;
  const current = new Date(start);
  while (current <= end) {
    const day = current.getDay();
    if (day !== 0 && day !== 6) {
      count++;
    }
    current.setDate(current.getDate() + 1);
  }
  return count;
}

export function LeaveForm() {
  const router = useRouter();
  const createMutation = useCreateLeave();
  const { data: balance } = useLeaveBalance();

  const [leaveType, setLeaveType] = useState<LeaveType>("FULL_DAY");
  const [startDate, setStartDate] = useState("");
  const [endDate, setEndDate] = useState("");
  const [reason, setReason] = useState("");

  const isHalfDay = leaveType !== "FULL_DAY";
  const effectiveEndDate = isHalfDay ? startDate : endDate;

  const leaveDays =
    startDate && effectiveEndDate
      ? isHalfDay
        ? 0.5
        : countWeekdays(startDate, effectiveEndDate)
      : 0;

  const isOverBalance = balance ? leaveDays > balance.totalRemaining : false;

  const canSubmit =
    startDate && effectiveEndDate && reason.trim() && leaveDays > 0 && !createMutation.isPending;

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!canSubmit) return;

    createMutation.mutate(
      {
        startDate,
        endDate: effectiveEndDate,
        leaveType,
        reason: reason.trim(),
      },
      {
        onSuccess: () => router.push("/leaves"),
      },
    );
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-6 max-w-md">
      {balance && (
        <div className="p-3 border rounded-lg bg-muted/50 text-sm">
          有給残日数: <span className="font-bold">{balance.totalRemaining} 日</span>
        </div>
      )}

      <div className="space-y-2">
        <Label>休暇種別</Label>
        <div className="flex gap-4">
          {(
            [
              ["FULL_DAY", "全日"],
              ["AM_HALF", "午前半休"],
              ["PM_HALF", "午後半休"],
            ] as const
          ).map(([value, label]) => (
            <label key={value} className="flex items-center gap-1.5 cursor-pointer">
              <input
                type="radio"
                name="leaveType"
                value={value}
                checked={leaveType === value}
                onChange={() => setLeaveType(value)}
              />
              <span className="text-sm">{label}</span>
            </label>
          ))}
        </div>
      </div>

      <div className="space-y-2">
        <Label htmlFor="startDate">開始日</Label>
        <Input
          id="startDate"
          type="date"
          value={startDate}
          onChange={(e) => setStartDate(e.target.value)}
          required
        />
      </div>

      {!isHalfDay && (
        <div className="space-y-2">
          <Label htmlFor="endDate">終了日</Label>
          <Input
            id="endDate"
            type="date"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
            min={startDate}
            required
          />
        </div>
      )}

      {leaveDays > 0 && (
        <div className="text-sm">
          対象日数: <span className="font-bold">{leaveDays} 日</span>（土日除く）
          {isOverBalance && (
            <p className="text-destructive mt-1">残日数を超えています（超過分は欠勤扱い）</p>
          )}
        </div>
      )}

      <div className="space-y-2">
        <Label htmlFor="reason">理由</Label>
        <textarea
          id="reason"
          className="flex min-h-[80px] w-full rounded-md border border-input bg-background px-3 py-2 text-sm"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          placeholder="申請理由を入力してください"
          required
          maxLength={500}
        />
      </div>

      <div className="flex gap-3">
        <Button type="button" variant="outline" onClick={() => router.push("/leaves")}>
          キャンセル
        </Button>
        <Button type="submit" disabled={!canSubmit}>
          申請する
        </Button>
      </div>
    </form>
  );
}
