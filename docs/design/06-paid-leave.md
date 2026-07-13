# 有給休暇申請機能 — 設計

要求仕様: `docs/requirements/02-paid-leave.md`

---

## ドメイン分析

### 新規ドメイン: `leave`（有給休暇）

| 責務 | 内容 |
|------|------|
| 有給申請の作成・承認・却下・取消 | LeaveRequest |
| 有給残日数の管理・付与 | LeaveBalance |

ドメイン間の依存:
- `leave` → `employee`（申請者・承認者の参照）
- `report` → `leave`（月次集計に有給日数を含める）

---

## Entity 定義

### LeaveRequest（有給休暇申請）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| requester | Employee | FK, NOT NULL | 申請者 |
| approver | Employee | FK, nullable | 承認/却下した上長（処理前は null） |
| startDate | LocalDate | NOT NULL | 開始日 |
| endDate | LocalDate | NOT NULL | 終了日（全日1日の場合 = startDate） |
| leaveType | LeaveType (enum) | NOT NULL | FULL_DAY / AM_HALF / PM_HALF |
| reason | String | NOT NULL | 申請理由 |
| status | LeaveStatus (enum) | NOT NULL | PENDING / APPROVED / REJECTED / CANCELLED |
| leaveDays | BigDecimal | NOT NULL | 消化日数（平日のみ。半日 = 0.5） |
| rejectReason | String | nullable | 却下理由 |
| version | Long | @Version | 楽観ロック |
| createdAt | Instant | NOT NULL | |
| updatedAt | Instant | NOT NULL | |

ビジネスルール:
- `startDate <= endDate`
- `leaveType` が `AM_HALF` / `PM_HALF` の場合、`startDate == endDate`（半日は1日のみ指定可能）
- `leaveDays` はシステムが計算（startDate〜endDate の平日数。半日は 0.5）
- 土日は自動スキップ（LEAVE-12）
- 残日数ゼロでも申請可能（超過分は欠勤扱い: LEAVE-10）
- 承認済み（APPROVED）のみ取消可能 → CANCELLED に遷移

### LeaveBalance（有給残高）

| フィールド | 型 | 制約 | 備考 |
|-----------|-----|------|------|
| id | UUID (v7) | PK | |
| employee | Employee | FK, NOT NULL | 対象社員 |
| fiscalYear | int | NOT NULL | 年度（開始年。例: 2026年度 = 2026） |
| grantedDays | BigDecimal | NOT NULL | 付与日数 |
| usedDays | BigDecimal | NOT NULL, DEFAULT 0 | 使用日数 |
| grantDate | LocalDate | NOT NULL | 付与日（入社応答日） |
| expiryDate | LocalDate | NOT NULL | 失効日（付与日 + 2年） |
| version | Long | @Version | 楽観ロック |
| createdAt | Instant | NOT NULL | |
| updatedAt | Instant | NOT NULL | |

ビジネスルール:
- 付与タイミング: 入社日の応答日（入社6ヶ月後に初回付与、以降1年ごと）
- 法定日数: 勤続0.5年=10日, 1.5年=11日, 2.5年=12日, 3.5年=14日, 4.5年=16日, 5.5年=18日, 6.5年以上=20日
- 有効期限: 付与日から2年（時効）
- 消化順: 古い年度から消化（FIFO）
- `remainingDays = grantedDays - usedDays`
- 複数年度の残高合計が「有給残日数」

---

## Enum 定義

### LeaveType（休暇種別）

```
FULL_DAY  — 全日休暇
AM_HALF   — 午前半休
PM_HALF   — 午後半休
```

### LeaveStatus（申請ステータス）

```
PENDING    — 申請中（承認待ち）
APPROVED   — 承認済み
REJECTED   — 却下
CANCELLED  — 取消済み（承認後に本人が取消）
```

---

## ドメイン関連図

```
                    ┌──────────────────┐
                    │    Employee      │
                    └──────┬──────┬────┘
                           │1     │1
                           │      │
                        N  │      │  N
         ┌─────────────────┘      └──────────────────┐
         │                                           │
┌────────▼──────────┐                   ┌────────────▼────────────┐
│  LeaveRequest     │                   │    LeaveBalance         │
├───────────────────┤                   ├─────────────────────────┤
│ startDate         │                   │ fiscalYear              │
│ endDate           │                   │ grantedDays             │
│ leaveType (enum)  │                   │ usedDays                │
│ reason            │                   │ grantDate               │
│ status (enum)     │                   │ expiryDate              │
│ leaveDays         │                   └─────────────────────────┘
│ rejectReason      │
│ approver → Employee│
└───────────────────┘
```

---

## DB 設計

### leave_requests（有給休暇申請）

```sql
CREATE TABLE leave_requests (
    id UUID PRIMARY KEY,
    requester_id UUID NOT NULL REFERENCES employees(id),
    approver_id UUID REFERENCES employees(id),
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    leave_type VARCHAR(20) NOT NULL CHECK (leave_type IN ('FULL_DAY', 'AM_HALF', 'PM_HALF')),
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
    leave_days DECIMAL(4,1) NOT NULL,
    reject_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_leave_dates CHECK (start_date <= end_date),
    CONSTRAINT chk_half_day_single CHECK (
        (leave_type = 'FULL_DAY') OR (start_date = end_date)
    )
);

CREATE INDEX idx_leave_requests_requester ON leave_requests(requester_id);
CREATE INDEX idx_leave_requests_status ON leave_requests(status);
CREATE INDEX idx_leave_requests_dates ON leave_requests(start_date, end_date);
```

### leave_balances（有給残高）

```sql
CREATE TABLE leave_balances (
    id UUID PRIMARY KEY,
    employee_id UUID NOT NULL REFERENCES employees(id),
    fiscal_year INT NOT NULL,
    granted_days DECIMAL(4,1) NOT NULL,
    used_days DECIMAL(4,1) NOT NULL DEFAULT 0,
    grant_date DATE NOT NULL,
    expiry_date DATE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_leave_balance_employee_year UNIQUE (employee_id, fiscal_year)
);

CREATE INDEX idx_leave_balances_employee ON leave_balances(employee_id);
CREATE INDEX idx_leave_balances_expiry ON leave_balances(expiry_date);
```

### Flyway マイグレーション

| ファイル | 内容 |
|---------|------|
| `V7__create_leave_requests.sql` | leave_requests テーブル |
| `V8__create_leave_balances.sql` | leave_balances テーブル |

---

## API 設計

### 有給休暇 (leave)

| メソッド | パス | 説明 | 権限 |
|---------|------|------|------|
| POST | `/api/leaves` | 有給申請 | 全ロール |
| GET | `/api/leaves` | 自分の申請一覧 | 全ロール |
| GET | `/api/leaves/balance` | 自分の有給残日数 | 全ロール |
| PATCH | `/api/leaves/{id}/cancel` | 承認済み有給の取消 | 全ロール（本人のみ） |
| GET | `/api/leaves/pending` | 承認待ち一覧 | 上長 |
| PATCH | `/api/leaves/{id}/approve` | 承認 | 上長 |
| PATCH | `/api/leaves/{id}/reject` | 却下 | 上長 |

---

### POST /api/leaves

有給休暇を申請する。

Request:
```json
{
  "startDate": "2026-07-14",
  "endDate": "2026-07-18",
  "leaveType": "FULL_DAY",
  "reason": "家族旅行のため"
}
```

Response (201):
```json
{
  "id": "019059d1-...",
  "startDate": "2026-07-14",
  "endDate": "2026-07-18",
  "leaveType": "FULL_DAY",
  "reason": "家族旅行のため",
  "status": "PENDING",
  "leaveDays": 5.0,
  "remainingBalance": 10.0,
  "createdAt": "2026-07-10T02:00:00Z"
}
```

バリデーション:
- `startDate <= endDate`
- 半日の場合 `startDate == endDate`
- `reason` 必須（1〜500文字）

---

### GET /api/leaves

自分の有給申請一覧。

Query Parameters:
- `status` (任意): `PENDING` / `APPROVED` / `REJECTED` / `CANCELLED`
- `year` (任意): 年度で絞り込み（例: `2026`）

Response (200):
```json
[
  {
    "id": "019059d1-...",
    "startDate": "2026-07-14",
    "endDate": "2026-07-18",
    "leaveType": "FULL_DAY",
    "reason": "家族旅行のため",
    "status": "APPROVED",
    "leaveDays": 5.0,
    "approverName": "鈴木一郎",
    "rejectReason": null,
    "createdAt": "2026-07-10T02:00:00Z"
  }
]
```

---

### GET /api/leaves/balance

自分の有給残日数を返す。

Response (200):
```json
{
  "totalRemaining": 12.5,
  "balances": [
    {
      "fiscalYear": 2025,
      "grantedDays": 10.0,
      "usedDays": 7.5,
      "remainingDays": 2.5,
      "grantDate": "2025-10-01",
      "expiryDate": "2027-09-30"
    },
    {
      "fiscalYear": 2026,
      "grantedDays": 11.0,
      "usedDays": 1.0,
      "remainingDays": 10.0,
      "grantDate": "2026-10-01",
      "expiryDate": "2028-09-30"
    }
  ]
}
```

---

### PATCH /api/leaves/{id}/cancel

承認済みの有給を取り消す。本人のみ操作可能。

Request: ボディなし

Response (200):
```json
{
  "id": "019059d1-...",
  "status": "CANCELLED",
  "leaveDays": 5.0
}
```

Error (409): ステータスが APPROVED 以外 / 楽観ロックエラー

---

### GET /api/leaves/pending

自部署メンバーの承認待ち有給申請一覧。上長向け。

Response (200):
```json
[
  {
    "id": "019059d1-...",
    "requesterId": "019059a1-...",
    "requesterName": "田中太郎",
    "startDate": "2026-07-14",
    "endDate": "2026-07-18",
    "leaveType": "FULL_DAY",
    "reason": "家族旅行のため",
    "leaveDays": 5.0,
    "createdAt": "2026-07-10T02:00:00Z"
  }
]
```

---

### PATCH /api/leaves/{id}/approve

有給申請を承認する。承認時に LeaveBalance の usedDays を加算。

Request: ボディなし

Response (200): 更新後の申請情報（`status: "APPROVED"`）

Error (409): 楽観ロックエラー / (404): 申請が見つからない

---

### PATCH /api/leaves/{id}/reject

有給申請を却下する。

Request:
```json
{ "reason": "繁忙期のため調整をお願いします" }
```

Response (200): 更新後の申請情報（`status: "REJECTED"`）

Error (409): 楽観ロックエラー

---

## エンドポイント × 権限マトリクス（有給追加分）

| エンドポイント | 未認証 | 一般社員 | 上長 | 管理者 |
|--------------|--------|---------|------|--------|
| POST /api/leaves | - | o | o | o |
| GET /api/leaves | - | o | o | o |
| GET /api/leaves/balance | - | o | o | o |
| PATCH /api/leaves/{id}/cancel | - | o | o | o |
| GET /api/leaves/pending | - | - | o | - |
| PATCH /api/leaves/{id}/approve | - | - | o | - |
| PATCH /api/leaves/{id}/reject | - | - | o | - |

---

## 月次集計への影響

既存の月次集計レスポンスに `leaveDays` を追加:

```json
{
  "employeeName": "田中太郎",
  "departmentName": "開発部",
  "workDays": 18,
  "totalWorkMinutes": 8640,
  "totalOvertimeMinutes": 480,
  "absentDays": 1,
  "leaveDays": 2.0
}
```

- 有給取得日は `workDays`（出勤日数）にカウントしない
- 有給取得日は `absentDays`（欠勤日数）にもカウントしない
- 残日数を超えた分のみ `absentDays` にカウント

---

## 画面設計

### 新規ページ

| パス | ページ名 | 概要 | 権限 |
|------|---------|------|------|
| `/leaves` | 有給申請一覧 | 自分の申請一覧・残日数表示 | 全ロール |
| `/leaves/new` | 有給申請作成 | 日付・種別・理由を入力して申請 | 全ロール |

### 既存ページへの追加

| パス | 追加内容 |
|------|---------|
| `/approvals` | 有給申請の承認待ちも表示（タブ切り替え: 勤怠修正 / 有給） |
| `/history` | 有給取得日を表示（「有給」バッジ） |
| `/admin/reports` | 月次集計に「有給日数」列を追加 |

### サイドバー追加

```
全ロール共通:
  🌴 有給休暇        → /leaves     ← 追加
```

---

### 有給申請一覧 (`/leaves`)

```
┌──────┬──────────────────────────────────┐
│      │  有給休暇            [新規申請]    │
│ サイ  │                                  │
│ ド   │  ┌─────────────────────────────┐  │
│ バー  │  │ 有給残日数: 12.5 日          │  │
│      │  │ (2025年度: 2.5日 + 2026年度: 10.0日) │
│      │  └─────────────────────────────┘  │
│      │                                  │
│      │  フィルタ: [全て ▼]               │
│      │                                  │
│      │  ┌──────────────────────────────┐ │
│      │  │ 期間        種別  日数 状態   │ │
│      │  │ 7/14〜7/18  全日  5.0 承認済 │ │
│      │  │ 7/22       午前  0.5 申請中 │ │
│      │  │ 6/10       全日  1.0 取消済 │ │
│      │  └──────────────────────────────┘ │
└──────┴──────────────────────────────────┘
```

コンポーネント:
- `LeaveBalanceSummary` — 有給残日数の表示（年度別内訳付き）
- `LeaveRequestList` — 申請一覧テーブル
- `LeaveStatusBadge` — ステータスバッジ（申請中=黄, 承認=緑, 却下=赤, 取消=灰）

---

### 有給申請作成 (`/leaves/new`)

```
┌──────┬──────────────────────────────────┐
│      │  有給休暇申請                     │
│ サイ  │                                  │
│ ド   │  有給残日数: 12.5 日              │
│ バー  │                                  │
│      │  休暇種別: (●) 全日 (○) 午前半休 (○) 午後半休 │
│      │                                  │
│      │  開始日:  [2026-07-14]            │
│      │  終了日:  [2026-07-18]  ※全日のみ │
│      │                                  │
│      │  対象日数: 5.0 日（土日除く）      │
│      │  ⚠️ 残日数を超えています（超過分は欠勤扱い） │
│      │                                  │
│      │  理由:                            │
│      │  ┌───────────────────────────┐    │
│      │  │ 家族旅行のため            │    │
│      │  └───────────────────────────┘    │
│      │                                  │
│      │  [キャンセル]  [申請する]           │
└──────┴──────────────────────────────────┘
```

コンポーネント:
- `LeaveForm` — 有給申請フォーム
  - 種別ラジオボタン（全日 / 午前半休 / 午後半休）
  - 全日: 開始日〜終了日を選択。土日を除いた日数を自動計算して表示
  - 半日: 日付を1つ選択（終了日フィールドは非表示）
  - 残日数超過時に警告メッセージ表示（申請はブロックしない）
- バリデーション: 開始日 <= 終了日、理由必須

---

### 承認待ち (`/approvals`) — タブ追加

```
┌──────┬──────────────────────────────────┐
│      │  承認待ち                         │
│ サイ  │                                  │
│ ド   │  [勤怠修正] [有給休暇]  ← タブ     │
│ バー  │                                  │
│      │  ┌──────────────────────────────┐ │
│      │  │ 申請者   期間      種別 日数  │ │
│      │  │ 田中太郎 7/14〜18  全日 5.0  │ │
│      │  │ 理由: 家族旅行のため          │ │
│      │  │         [承認] [却下]         │ │
│      │  └──────────────────────────────┘ │
└──────┴──────────────────────────────────┘
```

---

## パッケージ構成（追加分）

```
com.example.attendance
└── leave/
    ├── controller/
    │   └── LeaveController.java
    ├── service/
    │   ├── LeaveService.java          (interface)
    │   └── LeaveServiceImpl.java
    ├── repository/
    │   ├── LeaveRequestRepository.java
    │   └── LeaveBalanceRepository.java
    ├── entity/
    │   ├── LeaveRequest.java
    │   ├── LeaveBalance.java
    │   ├── LeaveType.java             (enum)
    │   └── LeaveStatus.java           (enum)
    └── dto/
        ├── LeaveCreateRequest.java    (record)
        ├── LeaveResponse.java         (record)
        ├── LeaveBalanceResponse.java   (record)
        ├── LeaveRejectRequest.java    (record)
        └── PendingLeaveResponse.java  (record)
```

Frontend:
```
packages/frontend/src/
├── app/(authenticated)/
│   └── leaves/
│       ├── page.tsx                   — 申請一覧
│       └── new/
│           └── page.tsx               — 新規申請
├── features/leave/
│   ├── LeaveBalanceSummary.tsx
│   ├── LeaveForm.tsx
│   ├── LeaveRequestList.tsx
│   ├── PendingLeaveList.tsx
│   ├── LeaveStatusBadge.tsx
│   ├── useLeaves.ts
│   └── leave-api.ts
```

---

## 承認フロー

| 申請者 | 承認者 |
| --- | --- |
| 一般社員 | 所属部署の上長 |
| 上長 | 自己承認 |
| 管理者（上長でない） | 所属部署の上長 |
| 管理者（上長を兼任） | 自己承認 |

勤怠修正と同じロジック。`CorrectionService` の承認者決定ロジックを共通化する。

---

## 状態遷移図

```
        ┌──────────┐
        │ PENDING  │
        └────┬─────┘
             │
     ┌───────┼───────┐
     │               │
     ▼               ▼
┌──────────┐   ┌──────────┐
│ APPROVED │   │ REJECTED │
└────┬─────┘   └──────────┘
     │
     ▼
┌──────────┐
│CANCELLED │
└──────────┘
```

- PENDING → APPROVED: 上長が承認（usedDays 加算）
- PENDING → REJECTED: 上長が却下
- APPROVED → CANCELLED: 申請者本人が取消（usedDays 減算）

---

## 設計判断まとめ

| 項目 | 決定 | 根拠 |
|------|------|------|
| 有給残高の管理単位 | 年度別に1レコード | 繰越・時効を年度単位で管理しやすい |
| 消化順 | 古い年度から（FIFO） | 時効による失効を最小化 |
| 土日判定 | Java の DayOfWeek で判定 | 祝日はスコープ外 |
| 承認ロジック | 勤怠修正と共通化 | DRY。同一の承認フロー |
| 半日有給の複数日申請 | 不可（1日のみ） | 半日×連続日の計算が複雑になるため |
| LeaveBalance の付与 | バッチ or 初回アクセス時に遅延生成 | デモ用には初期データで付与済み |
