import { render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { NhomLoaiNgoaiLe } from "./xac-minh-lua-chon";

function renderNhom(chiSoKyTruoc: number, chiSoHienTai: number) {
  render(
    <NhomLoaiNgoaiLe
      giaTri=""
      chiSoKyTruoc={chiSoKyTruoc}
      chiSoHienTai={chiSoHienTai}
      onChange={vi.fn()}
      onBlur={vi.fn()}
    />,
  );
}

describe("NhomLoaiNgoaiLe: câu giải thích loại bị tắt đọc được bằng trình đọc màn hình (spec 0019, AC-15, AC-18)", () => {
  it("số giảm: 'Chấp nhận số đọc' bị tắt và mang câu giải thích làm mô tả", () => {
    renderNhom(9990, 5);
    const o = screen.getByRole("radio", { name: "Chấp nhận số đọc" });
    expect(o).toBeDisabled();
    expect(o).toHaveAccessibleDescription("Bị tắt vì chỉ số hiện tại (5) nhỏ hơn chỉ số kỳ trước (9.990).");
  });

  it("số không giảm: 'Quay vòng số' bị tắt và mang câu giải thích làm mô tả", () => {
    renderNhom(110, 130);
    const o = screen.getByRole("radio", { name: "Quay vòng số" });
    expect(o).toBeDisabled();
    expect(o).toHaveAccessibleDescription("Bị tắt vì chỉ số hiện tại (130) không nhỏ hơn chỉ số kỳ trước (110).");
  });

  it("id của ô chọn không chứa khoảng trắng", () => {
    renderNhom(110, 130);
    for (const o of screen.getAllByRole("radio")) {
      expect(o.id).not.toMatch(/\s/);
    }
  });
});
