"use client";

import { useLeaveBalance } from "./useLeaves";

export function LeaveBalanceSummary() {
  const { data: balance, isLoading } = useLeaveBalance();

  if (isLoading) {
    return <div className="p-4 border rounded-lg">読み込み中...</div>;
  }

  if (!balance) {
    return null;
  }

  return (
    <div className="p-4 border rounded-lg bg-muted/50">
      <div className="text-sm text-muted-foreground">有給残日数</div>
      <div className="text-2xl font-bold">{balance.totalRemaining} 日</div>
      {balance.balances.length > 0 && (
        <div className="mt-2 text-xs text-muted-foreground">
          {balance.balances.map((b) => (
            <div key={b.fiscalYear}>
              {b.fiscalYear}年度: {b.remainingDays}日 （付与{b.grantedDays}日 / 使用{b.usedDays}日）
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
