import { fireEvent, render, within } from "@testing-library/react";
import { createElement } from "react";
import { type Mock, beforeEach, describe, expect, it, vi } from "vitest";
import { ClockButtons } from "./ClockButtons";
import { useClockIn, useClockOut, useTodayStatus } from "./useAttendance";

vi.mock("./useAttendance", () => ({
  useTodayStatus: vi.fn(),
  useClockIn: vi.fn(),
  useClockOut: vi.fn(),
}));

vi.mock("@/components/ui/skeleton", () => ({
  Skeleton: (props: Record<string, unknown>) =>
    createElement("div", { "data-testid": "skeleton", ...props }),
}));

const mockClockInMutate = vi.fn();
const mockClockOutMutate = vi.fn();

function setupMocks(
  status: "NOT_CLOCKED_IN" | "CLOCKED_IN" | "CLOCKED_OUT",
  overrides: { isPendingIn?: boolean; isPendingOut?: boolean } = {},
) {
  (useTodayStatus as Mock).mockReturnValue({
    data: { status, records: [] },
    isLoading: false,
  });
  (useClockIn as Mock).mockReturnValue({
    mutate: mockClockInMutate,
    isPending: overrides.isPendingIn ?? false,
  });
  (useClockOut as Mock).mockReturnValue({
    mutate: mockClockOutMutate,
    isPending: overrides.isPendingOut ?? false,
  });
}

describe("ClockButtons — メモ入力機能", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe("MEMO-02: テキスト欄の表示", () => {
    it("未出勤時にメモ入力欄が表示される", () => {
      // Arrange
      setupMocks("NOT_CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);

      // Assert
      const memoInput = view.getByPlaceholderText(/メモ/);
      expect(memoInput).toBeInTheDocument();
    });

    it("勤務中（CLOCKED_IN）にメモ入力欄が表示される", () => {
      // Arrange
      setupMocks("CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);

      // Assert
      const memoInput = view.getByPlaceholderText(/メモ/);
      expect(memoInput).toBeInTheDocument();
    });

    it("退勤済み（CLOCKED_OUT）にはメモ入力欄が表示されない", () => {
      // Arrange
      setupMocks("CLOCKED_OUT");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);

      // Assert
      const memoInput = view.queryByPlaceholderText(/メモ/);
      expect(memoInput).not.toBeInTheDocument();
    });
  });

  describe("MEMO-01: 出勤打刻時にメモを送信", () => {
    it("メモを入力して出勤ボタンを押すとメモ付きで送信される", () => {
      // Arrange
      setupMocks("NOT_CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const memoInput = view.getByPlaceholderText(/メモ/);
      fireEvent.change(memoInput, { target: { value: "電車遅延のため遅刻" } });
      const clockInButton = view.getByRole("button", { name: /出勤/ });
      fireEvent.click(clockInButton);

      // Assert
      expect(mockClockInMutate).toHaveBeenCalledWith("電車遅延のため遅刻");
    });

    it("メモ未入力で出勤ボタンを押すとnullで送信される", () => {
      // Arrange
      setupMocks("NOT_CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const clockInButton = view.getByRole("button", { name: /出勤/ });
      fireEvent.click(clockInButton);

      // Assert
      expect(mockClockInMutate).toHaveBeenCalledWith(null);
    });
  });

  describe("MEMO-01: 退勤打刻時にメモを送信", () => {
    it("メモを入力して退勤ボタンを押すとメモ付きで送信される", () => {
      // Arrange
      setupMocks("CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const memoInput = view.getByPlaceholderText(/メモ/);
      fireEvent.change(memoInput, { target: { value: "客先直帰" } });
      const clockOutButton = view.getByRole("button", { name: /退勤/ });
      fireEvent.click(clockOutButton);

      // Assert
      expect(mockClockOutMutate).toHaveBeenCalledWith("客先直帰");
    });

    it("メモ未入力で退勤ボタンを押すとnullで送信される", () => {
      // Arrange
      setupMocks("CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const clockOutButton = view.getByRole("button", { name: /退勤/ });
      fireEvent.click(clockOutButton);

      // Assert
      expect(mockClockOutMutate).toHaveBeenCalledWith(null);
    });
  });

  describe("MEMO-01: 文字数制限", () => {
    it("100文字以内のメモは入力できる", () => {
      // Arrange
      setupMocks("NOT_CLOCKED_IN");
      const memo100 = "あ".repeat(100);

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const memoInput = view.getByPlaceholderText(/メモ/) as HTMLInputElement;
      fireEvent.change(memoInput, { target: { value: memo100 } });

      // Assert
      expect(memoInput.value).toHaveLength(100);
    });

    it("メモ入力欄にmaxLength=100が設定されている", () => {
      // Arrange
      setupMocks("NOT_CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const memoInput = view.getByPlaceholderText(/メモ/);

      // Assert
      expect(memoInput).toHaveAttribute("maxLength", "100");
    });
  });

  describe("MEMO-02: 打刻後にテキスト欄がクリアされる", () => {
    it("出勤打刻後にテキスト欄がクリアされる", () => {
      // Arrange
      setupMocks("NOT_CLOCKED_IN");

      // Act
      const { container } = render(<ClockButtons />);
      const view = within(container);
      const memoInput = view.getByPlaceholderText(/メモ/) as HTMLInputElement;
      fireEvent.change(memoInput, { target: { value: "テストメモ" } });
      const clockInButton = view.getByRole("button", { name: /出勤/ });
      fireEvent.click(clockInButton);

      // Assert
      expect(memoInput.value).toBe("");
    });
  });
});
