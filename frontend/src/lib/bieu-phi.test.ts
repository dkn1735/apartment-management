import { describe, expect, it } from "vitest";
import {
  congThang,
  formatGiaKhoan,
  formatThangNam,
  hauToDonVi,
  laKhoanBacGia,
  laKhoanHopLe,
  phienBanMoiNhatCuaKhoan,
  toneTrangThaiBieuPhi,
  type KhoanBieuPhiResponse,
  type PhienBanBieuPhiResponse,
} from "./bieu-phi";

function taoPhienBan(partial: Partial<PhienBanBieuPhiResponse> = {}): PhienBanBieuPhiResponse {
  return {
    maBieuPhi: "BP00000001",
    khoan: "PHI_QUAN_LY",
    tenBieuPhi: "Phí quản lý",
    donViTinh: "m²",
    thangHieuLuc: "2026-01",
    ngayHieuLuc: "2026-01-01",
    donGia: 8000,
    bacGia: [],
    canCu: null,
    trangThai: "Đang áp dụng",
    banHanhLuc: "2025-12-20T02:00:00Z",
    coTheHuy: false,
    ...partial,
  };
}

describe("lib/bieu-phi (spec 0023, AC-13, AC-15)", () => {
  it("hauToDonVi suy từ khoan cho đủ 7 khoản", () => {
    expect(hauToDonVi("PHI_QUAN_LY")).toBe("đ/m²/tháng");
    expect(hauToDonVi("GUI_XE_O_TO")).toBe("đ/xe/tháng");
    expect(hauToDonVi("GUI_XE_MAY")).toBe("đ/xe/tháng");
    expect(hauToDonVi("GUI_XE_MAY_DIEN")).toBe("đ/xe/tháng");
    expect(hauToDonVi("GUI_XE_DAP")).toBe("đ/xe/tháng");
    expect(hauToDonVi("DIEN")).toBe("đ/kWh");
    expect(hauToDonVi("NUOC")).toBe("đ/m³");
  });

  it("formatGiaKhoan định dạng số Việt Nam kèm hậu tố đơn vị", () => {
    expect(formatGiaKhoan(1200000, "GUI_XE_O_TO")).toBe("1.200.000 đ/xe/tháng");
    expect(formatGiaKhoan(8000, "PHI_QUAN_LY")).toBe("8.000 đ/m²/tháng");
    expect(formatGiaKhoan(0, "GUI_XE_DAP")).toBe("0 đ/xe/tháng");
    expect(formatGiaKhoan(null, "DIEN")).toBe("—");
  });

  it("formatThangNam chuyển YYYY-MM thành MM/YYYY", () => {
    expect(formatThangNam("2026-12")).toBe("12/2026");
    expect(formatThangNam("2027-01")).toBe("01/2027");
    expect(formatThangNam("2026-13")).toBe("—");
    expect(formatThangNam(null)).toBe("—");
  });

  it("congThang cộng tháng qua ranh giới năm chính xác", () => {
    expect(congThang("2026-12", 1)).toBe("2027-01");
    expect(congThang("2026-12", 24)).toBe("2028-12");
    expect(congThang("2026-01", 0)).toBe("2026-01");
  });

  it("phienBanMoiNhatCuaKhoan ưu tiên bản cuối sapApDung rồi đến dangApDung", () => {
    const dangApDung = taoPhienBan({ maBieuPhi: "BP00000001", thangHieuLuc: "2026-01" });
    const sap1 = taoPhienBan({ maBieuPhi: "BP00000002", thangHieuLuc: "2027-01", trangThai: "Sắp áp dụng" });
    const sap2 = taoPhienBan({ maBieuPhi: "BP00000003", thangHieuLuc: "2027-03", trangThai: "Sắp áp dụng" });

    const khoan: KhoanBieuPhiResponse = {
      khoan: "PHI_QUAN_LY",
      loaiDichVu: "Phí quản lý",
      tenKhoan: "Phí quản lý",
      donViTinh: "m²",
      kieuGia: "DON_GIA",
      dangApDung,
      sapApDung: [sap1, sap2],
    };
    expect(phienBanMoiNhatCuaKhoan(khoan)?.maBieuPhi).toBe("BP00000003");
    expect(phienBanMoiNhatCuaKhoan({ ...khoan, sapApDung: [] })?.maBieuPhi).toBe("BP00000001");
    expect(phienBanMoiNhatCuaKhoan({ ...khoan, dangApDung: null, sapApDung: [] })).toBeNull();
  });

  it("toneTrangThaiBieuPhi, laKhoanHopLe và laKhoanBacGia", () => {
    expect(toneTrangThaiBieuPhi("Đang áp dụng")).toBe("success");
    expect(toneTrangThaiBieuPhi("Sắp áp dụng")).toBe("info");
    expect(toneTrangThaiBieuPhi("Hết hiệu lực")).toBe("neutral");
    expect(toneTrangThaiBieuPhi("Đã hủy")).toBe("danger");
    expect(laKhoanHopLe("DIEN")).toBe(true);
    expect(laKhoanHopLe("KHONG_TON_TAI")).toBe(false);
    expect(laKhoanBacGia("DIEN")).toBe(true);
    expect(laKhoanBacGia("NUOC")).toBe(true);
    expect(laKhoanBacGia("PHI_QUAN_LY")).toBe(false);
  });
});
