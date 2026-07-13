"use client";

import { useState } from "react";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/features/auth/useAuth";
import { PendingCorrectionList } from "@/features/correction/PendingCorrectionList";
import { PendingLeaveList } from "@/features/leave/PendingLeaveList";

type Tab = "corrections" | "leaves";

export default function ApprovalsPage() {
  const { user } = useAuth();
  const [activeTab, setActiveTab] = useState<Tab>("corrections");

  if (!user?.isManager) {
    return (
      <div className="flex items-center justify-center min-h-[400px]">
        <p className="text-muted-foreground">このページを閲覧する権限がありません</p>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-bold">承認</h1>

      <div className="flex gap-2 border-b pb-2">
        <Button
          variant={activeTab === "corrections" ? "default" : "outline"}
          size="sm"
          onClick={() => setActiveTab("corrections")}
        >
          勤怠修正
        </Button>
        <Button
          variant={activeTab === "leaves" ? "default" : "outline"}
          size="sm"
          onClick={() => setActiveTab("leaves")}
        >
          有給休暇
        </Button>
      </div>

      {activeTab === "corrections" && <PendingCorrectionList />}
      {activeTab === "leaves" && <PendingLeaveList />}
    </div>
  );
}
