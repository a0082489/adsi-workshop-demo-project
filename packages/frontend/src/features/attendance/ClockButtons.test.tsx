import { render, within } from "@testing-library/react";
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

describe("ClockButtons", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("出勤済み（CLOCKED_IN）の場合、出勤ボタンが無効化される", () => {
    // Arrange
    setupMocks("CLOCKED_IN");

    // Act
    const { container } = render(<ClockButtons />);
    const view = within(container);
    const clockInButton = view.getByRole("button", { name: /出勤/ });

    // Assert
    expect(clockInButton).toBeDisabled();
  });

  it("退勤済み（CLOCKED_OUT）の場合、出勤ボタンが無効化される", () => {
    // Arrange
    setupMocks("CLOCKED_OUT");

    // Act
    const { container } = render(<ClockButtons />);
    const view = within(container);
    const clockInButton = view.getByRole("button", { name: /出勤/ });

    // Assert
    expect(clockInButton).toBeDisabled();
  });

  it("未出勤（NOT_CLOCKED_IN）の場合のみ、出勤ボタンが有効である", () => {
    // Arrange
    setupMocks("NOT_CLOCKED_IN");

    // Act
    const { container } = render(<ClockButtons />);
    const view = within(container);
    const clockInButton = view.getByRole("button", { name: /出勤/ });

    // Assert
    expect(clockInButton).toBeEnabled();
  });
});
