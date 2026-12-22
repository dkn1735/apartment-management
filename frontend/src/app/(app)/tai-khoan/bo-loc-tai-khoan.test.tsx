import { describe, expect, it, vi } from "vitest";
import { LOC_CHUA_CO_HO_SO, LOC_CHUA_PHAN_CONG } from "@/lib/tai-khoan";
import { chonToa, docBoLoc, luaChonToa } from "./bo-loc-tai-khoan";
import { cotTaiKhoan } from "./cot-tai-khoan";

const TOA = [
  { maToaNha: "B", tenToaNha: "Tòa Ánh Dương" },
  { maToaNha: "A", tenToaNha: "Tòa Bình Minh" },
];
const CUOI = { value: LOC_CHUA_PHAN_CONG, label: "Chưa được gán tòa" };

describe("luaChonToa (spec 0044, AC-6, AC-8)", () => {
  it("giữ đúng thứ tự server trả, lựa chọn đặc biệt ở cuối (AC-6)", () => {
    expect(luaChonToa(TOA, true, undefined, false, CUOI)).toEqual([
      { value: "B", label: "Tòa Ánh Dương" },
      { value: "A", label: "Tòa Bình Minh" },
      CUOI,
    ]);
  });

  it("mã lạ thành lựa chọn tạm ngay trước lựa chọn đặc biệt, có hậu tố khi đã tải (AC-8)", () => {
    expect(luaChonToa(TOA, true, "ZZ", false, CUOI).slice(-2)).toEqual([
      { value: "ZZ", label: "ZZ (không có trong danh sách)" },
      CUOI,
    ]);
  });

  it("chưa tải xong hoặc lỗi thì lựa chọn tạm chỉ mang mã (AC-8, AC-9)", () => {
    expect(luaChonToa([], false, "ZZ", false, CUOI)).toEqual([{ value: "ZZ", label: "ZZ" }, CUOI]);
  });

  it("so mã phân biệt hoa thường: a khác A (AC-8)", () => {
    expect(luaChonToa(TOA, true, "a", false, CUOI).map((lc) => lc.value)).toEqual(["B", "A", "a", LOC_CHUA_PHAN_CONG]);
  });

  it("mã khớp đúng một tòa thì không thêm lựa chọn tạm (AC-8)", () => {
    expect(luaChonToa(TOA, true, "A", false, CUOI)).toHaveLength(3);
  });

  it("đang chọn lựa chọn đặc biệt thì không thêm lựa chọn tạm (AC-8)", () => {
    expect(luaChonToa(TOA, true, "ZZ", true, CUOI).map((lc) => lc.value)).toEqual(["B", "A", LOC_CHUA_PHAN_CONG]);
  });
});

describe("docBoLoc (spec 0044, AC-6)", () => {
  it("đọc hai tham số mới từ URL", () => {
    expect(docBoLoc(new URLSearchParams("maToaNhaPhuTrach=A&chuaPhanCongToa=true&page=2"))).toEqual({
      maToaNhaPhuTrach: "A",
      chuaPhanCongToa: "true",
    });
  });

  it("bỏ qua tham số rỗng và tham số không phải bộ lọc", () => {
    expect(docBoLoc(new URLSearchParams("maToaNhaPhuTrach=&khac=x"))).toEqual({});
  });
});

describe("chonToa của ô Tòa (spec 0043) không đụng tham số mới (spec 0044, invariant)", () => {
  it("chỉ ghi maToaNha, chuaCoHoSo và bỏ page", () => {
    const capNhatUrl = vi.fn();
    chonToa(capNhatUrl, LOC_CHUA_CO_HO_SO);
    expect(capNhatUrl).toHaveBeenCalledWith(
      { maToaNha: undefined, chuaCoHoSo: "true", page: undefined },
      { themLichSu: true },
    );
  });
});

describe("cotTaiKhoan (spec 0044, AC-10)", () => {
  const tieuDe = (laAdmin: boolean) => cotTaiKhoan(laAdmin).map((c) => c.header);

  it("Admin có cột Tòa phụ trách ngay sau cột Tòa", () => {
    const cot = tieuDe(true);
    expect(cot.indexOf("Tòa phụ trách")).toBe(cot.indexOf("Tòa") + 1);
  });

  it("người khác không có cột Tòa phụ trách", () => {
    expect(tieuDe(false)).not.toContain("Tòa phụ trách");
    expect(tieuDe(false)).toContain("Tòa");
  });

  it("trả mảng ổn định giữa các lần gọi để bảng không dựng lại cột", () => {
    expect(cotTaiKhoan(true)).toBe(cotTaiKhoan(true));
    expect(cotTaiKhoan(false)).toBe(cotTaiKhoan(false));
  });
});
