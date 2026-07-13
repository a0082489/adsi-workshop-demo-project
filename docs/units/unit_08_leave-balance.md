# Unit 08: 有給残高管理

## 概要

有給残日数の管理・付与・消化ロジック。LeaveBalance テーブルと、残高照会・法定付与の実装。

## Phase

**Phase D-B**（有給 Phase B: Unit 07 と Unit 08 は並列実装可能）

前提: Phase D-A（インターフェース定義）が完了していること

## 依存

- `employee` — 対象社員・入社日の参照
- `leave` の Phase D-A — Entity・DTO・Enum・Flyway が定義済み

## ユーザーストーリー

| ID | ストーリー | ロール |
| --- | --- | --- |
| LEAVE-05 | 自分の有給残日数を確認できる | 全ロール |
| LEAVE-11 | 有給日数は入社日の応答日に法定日数が自動付与される | システム |

## テーブル

- `leave_balances`（Flyway V8）

## API

| メソッド | パス | 説明 |
|---------|------|------|
| GET | `/api/leaves/balance` | 自分の有給残日数 |

## ビジネスルール

### 法定付与日数

| 勤続年数 | 付与日数 |
| --- | --- |
| 0.5年（入社6ヶ月） | 10日 |
| 1.5年 | 11日 |
| 2.5年 | 12日 |
| 3.5年 | 14日 |
| 4.5年 | 16日 |
| 5.5年 | 18日 |
| 6.5年以上 | 20日 |

### 付与タイミング

- 入社日の応答日に付与（社員ごとに異なる）
- 例: 2025/4/1 入社 → 2025/10/1 に初回10日 → 2026/10/1 に11日

### その他

- 有効期限: 付与日から2年（時効）
- 消化順: 古い年度から（FIFO）
- 残日数 = Σ(grantedDays - usedDays) ※有効期限内のもののみ
- デモ用: 初期データで各社員に付与済みの残高を設定

## Backend 実装対象

- `LeaveBalanceController`（または `LeaveController` に含める）
- `LeaveBalanceService` / `LeaveBalanceServiceImpl`
- `LeaveBalanceRepository`
- DTO: `LeaveBalanceResponse`
- Value Object: `LegalLeaveDays`（法定日数計算）
- テスト: 法定付与日数計算のユニットテスト、Service テスト

## Frontend 実装対象

- `LeaveBalanceSummary` コンポーネント（年度別内訳付き残日数表示）
- `/leaves` ページ内に表示
- `/leaves/new` ページ内に残日数表示 + 超過警告
