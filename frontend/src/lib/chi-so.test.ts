import { describe, expect, it } from "vitest";
import {
  chiSoNhap,
  chuanHoaChiSo,
  chuanHoaSoSeri,
  doDaiCodePoint,
  duocQuanLyDongHo,
  formatChiSo,
  formatKyHienTai,
  hienKhoiDongHo,
  parseChiSo,
  toneLoaiDongHo,
  toneTinhTrangKy,
  toneTrangThaiDongHo,
} from "./chi-so";

describe("chi-so helpers (spec 0017)", () => {
  describe("formatChiSo, chiSoNhap, chuanHoaChiSo, parseChiSo (AC-8, AC-11, AC-17)", () => {
    it("formats finite numbers in vi-VN locale and returns placeholder for nullish or invalid numbers", () => {
      expect(formatChiSo(0)).toBe("0");
      expect(formatChiSo(1234.5)).toBe("1.234,5");
      expect(formatChiSo(1234.56)).toBe("1.234,56");
      expect(formatChiSo(null)).toBe("—");
      expect(formatChiSo(undefined)).toBe("—");
      expect(formatChiSo(Number.NaN)).toBe("—");
      expect(formatChiSo(Number.POSITIVE_INFINITY)).toBe("—");
    });

    it("converts stored numbers to comma input strings and normalizes comma back to dot", () => {
      expect(chiSoNhap(0)).toBe("0");
      expect(chiSoNhap(1234.5)).toBe("1234,5");
      expect(chuanHoaChiSo(" 1234,5 ")).toBe("1234.5");
    });

    it.each([
      ["0", 0],
      ["125", 125],
      ["1234,5", 1234.5],
      [" 1234.56 ", 1234.56],
      ["9999999999.99", 9999999999.99],
    ])("parses valid meter reading %s as %s", (raw, expected) => {
      expect(parseChiSo(raw)).toBe(expected);
    });

    it.each(["", "   ", "-1", "1.001", "1,234", "10000000000", "abc", "12a", ".5"])(
      "rejects invalid meter reading %s",
      (raw) => {
        expect(parseChiSo(raw)).toBeUndefined();
      },
    );
  });

  describe("chuanHoaSoSeri & doDaiCodePoint (AC-8)", () => {
    it("strips all whitespace and uppercases normalized serial numbers", () => {
      expect(chuanHoaSoSeri(" ab 12\t-c/3.4 ")).toBe("AB12-C/3.4");
      expect(chuanHoaSoSeri("   ")).toBe("");
    });

    it("counts trimmed Unicode code points after NFC normalization", () => {
      const nfd = "e\u0301";
      expect(doDaiCodePoint(`  ${nfd}  `)).toBe(1);
      expect(doDaiCodePoint("😀a")).toBe(2);
    });
  });

  describe("formatKyHienTai (AC-17)", () => {
    it("formats YYYY-MM to MM/yyyy and returns undefined for invalid values", () => {
      expect(formatKyHienTai("2026-11")).toBe("11/2026");
      expect(formatKyHienTai(" 2026-01 ")).toBe("01/2026");
      expect(formatKyHienTai("2026/11")).toBeUndefined();
      expect(formatKyHienTai("2026-1")).toBeUndefined();
      expect(formatKyHienTai(null)).toBeUndefined();
      expect(formatKyHienTai(undefined)).toBeUndefined();
    });
  });

  describe("role helpers & tones (AC-18, AC-19)", () => {
    it("allows meter management only for BAN_QUAN_LY", () => {
      expect(duocQuanLyDongHo(["BAN_QUAN_LY"])).toBe(true);
      expect(duocQuanLyDongHo(["KY_THUAT", "BAN_QUAN_LY"])).toBe(true);
      expect(duocQuanLyDongHo(["KY_THUAT"])).toBe(false);
      expect(duocQuanLyDongHo(["KE_TOAN"])).toBe(false);
      expect(duocQuanLyDongHo(["BAN_QUAN_TRI"])).toBe(false);
      expect(duocQuanLyDongHo(["CU_DAN"])).toBe(false);
      expect(duocQuanLyDongHo([])).toBe(false);
      expect(duocQuanLyDongHo(undefined)).toBe(false);
    });

    it("shows apartment meter block to staff when editable and to residents when read only", () => {
      expect(hienKhoiDongHo(["BAN_QUAN_LY"], true)).toBe(true);
      expect(hienKhoiDongHo(["BAN_QUAN_TRI"], true)).toBe(true);
      expect(hienKhoiDongHo(["KE_TOAN"], true)).toBe(true);
      expect(hienKhoiDongHo(["KY_THUAT"], true)).toBe(false);
      expect(hienKhoiDongHo(["CU_DAN"], true)).toBe(false);

      expect(hienKhoiDongHo(["CU_DAN"], false)).toBe(true);
      expect(hienKhoiDongHo(["BAN_QUAN_LY"], false)).toBe(false);
      expect(hienKhoiDongHo(undefined, true)).toBe(false);
    });

    it("maps status, period state, and meter type to expected badge tones", () => {
      expect(toneTrangThaiDongHo("Đang hoạt động")).toBe("success");
      expect(toneTrangThaiDongHo("Ngừng sử dụng")).toBe("neutral");
      expect(toneTinhTrangKy("Đã ghi")).toBe("success");
      expect(toneTinhTrangKy("Chưa ghi")).toBe("info");
      expect(toneTinhTrangKy("Chờ xác minh")).toBe("warning");
      expect(toneTinhTrangKy("Không ghi được")).toBe("danger");
      expect(toneLoaiDongHo("Điện")).toBe("warning");
      expect(toneLoaiDongHo("Nước")).toBe("info");
    });
  });
});
