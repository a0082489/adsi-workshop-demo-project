# Unit 07: 有給休暇申請

## 概要

有給休暇の申請・承認・却下・取消機能。LeaveRequest テーブルと、申請〜承認フローの実装。

## Phase

**Phase D-B**（有給 Phase B: Unit 07 と Unit 08 は並列実装可能）

前提: Phase D-A（インターフェース定義）が完了していること

## 依存

- `employee` — 申請者・承認者の参照
- `leave` の Phase D-A — Entity・DTO・Enum・Flyway が定義済み

## ユーザーストーリー

| ID | ストーリー | ロール |
| --- | --- | --- |
| LEAVE-01 | 有給休暇を申請できる（日付・理由を入力） | 全ロール |
| LEAVE-02 | 半日有給（午前休・午後休）を申請できる | 全ロール |
| LEAVE-03 | 連続した複数日の有給をまとめて1件で申請できる | 全ロール |
| LEAVE-04 | 自分の有給申請一覧と状態を確認できる | 全ロール |
| LEAVE-06 | 承認済みの有給申請を取り消せる | 全ロール |
| LEAVE-07 | 自部署メンバーの有給申請を一覧で確認できる | 上長 |
| LEAVE-08 | 自部署メンバーの有給申請を承認または却下できる | 上長 |
| LEAVE-10 | 有給残日数がゼロでも申請可能（超過分は欠勤扱い） | システム |
| LEAVE-12 | 複数日申請時、土日は自動スキップされ平日のみカウント | システム |

## テーブル

- `leave_requests`（Flyway V7）

## API

| メソッド | パス | 説明 |
|---------|------|------|
| POST | `/api/leaves` | 有給申請 |
| GET | `/api/leaves` | 自分の申請一覧 |
| PATCH | `/api/leaves/{id}/cancel` | 取消 |
| GET | `/api/leaves/pending` | 承認待ち一覧（上長） |
| PATCH | `/api/leaves/{id}/approve` | 承認 |
| PATCH | `/api/leaves/{id}/reject` | 却下 |

## ビジネスルール

- 土日自動スキップ（平日のみカウント）
- 半日有給は1日のみ指定可能（startDate == endDate）
- startDate <= endDate
- 承認時に LeaveBalance の usedDays を加算
- 取消時に LeaveBalance の usedDays を減算
- 承認フローは勤怠修正と同じ（所属部署の上長、上長は自己承認）

## Backend 実装対象

- `LeaveController`
- `LeaveService` / `LeaveServiceImpl`
- `LeaveRequestRepository`
- DTO: `LeaveCreateRequest`, `LeaveResponse`, `LeaveRejectRequest`, `PendingLeaveResponse`
- テスト: Service テスト、Controller テスト、統合テスト

## Frontend 実装対象

- `/leaves` ページ（申請一覧）
- `/leaves/new` ページ（新規申請フォーム）
- `/approvals` にタブ追加（有給承認）
- サイドバーに「有給休暇」メニュー追加
- コンポーネント: `LeaveRequestList`, `LeaveForm`, `PendingLeaveList`, `LeaveStatusBadge`
- API: `leave-api.ts`, hooks: `useLeaves.ts`
