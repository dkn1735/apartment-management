import { describe, expect, it } from "vitest";
import { chonDongHoTiepTheo, parseChiSoDoc, phanLoaiChiSo, soSanhNoiLap, type DongHo } from "./chi-so";

const MAU_DONG_HO: DongHo = {
  maDongHo: "DH00000001",
  loaiDongHo: "Điện",
  maCanHo: "A-0101",
  maKhuVuc: null,
  tenKhuVuc: null,
  maToaNha: "A",
  viTriLapDat: "Hộp kỹ thuật tầng 1",
  soSeri: "EL-001",
  trangThaiDongHo: "Đang hoạt động",
  chiSoBanDau: 100,
  ngayLapDat: "2026-01-01",
  chiSoCuoi: null,
  ngayNgung: null,
  lyDoNgung: null,
  maDongHoThayCho: null,
  maDongHoThayThe: null,
  chiSoGanNhat: 100,
  kyHienTai: "2026-11",
  tinhTrangKy: "Chưa ghi",
  hoTenNguoiCapNhat: null,
  capNhatLuc: null,
};

describe("parseChiSoDoc (spec 0018, AC-16)", () => {
  it("chấp nhận số nguyên, số có 1 dấu phẩy hoặc chấm và tối đa 2 chữ số thập phân", () => {
    expect(parseChiSoDoc("1234,5")).toBe(1234.5);
    expect(parseChiSoDoc(" 0,05 ")).toBe(0.05);
    expect(parseChiSoDoc("9999999999.99")).toBe(9999999999.99);
    expect(parseChiSoDoc("9999999999,99")).toBe(9999999999.99);
  });

  it("từ chối số có 3 chữ số sau dấu chấm hoặc phẩy và giá trị vượt ngưỡng", () => {
    expect(parseChiSoDoc("1.234")).toBeUndefined();
    expect(parseChiSoDoc("1,234")).toBeUndefined();
    expect(parseChiSoDoc("10000000000")).toBeUndefined();
    expect(parseChiSoDoc("-5")).toBeUndefined();
    expect(parseChiSoDoc("12a")).toBeUndefined();
    expect(parseChiSoDoc("")).toBeUndefined();
  });
});

describe("phanLoaiChiSo (spec 0018, Thuật ngữ)", () => {
  it("nhận diện giảm, bình thường và tăng vọt chính xác ở biên", () => {
    expect(phanLoaiChiSo(99.99, 100, 10)).toEqual({
      loai: "GIAM",
      batThuong: true,
      trangThaiGhi: "Chờ xác minh ngoại lệ",
      luongTieuThu: null,
      tangBatThuong: false,
    });

    // 130.99 - 100 = 30.99 <= 3 * 10.33 (30.99) -> bình thường
    expect(phanLoaiChiSo(130.99, 100, 10.33)).toEqual({
      loai: "BINH_THUONG",
      batThuong: false,
      trangThaiGhi: "Đã ghi nhận",
      luongTieuThu: 30.99,
      tangBatThuong: false,
    });

    // 131 - 100 = 31 > 30.99 -> tăng vọt
    expect(phanLoaiChiSo(131, 100, 10.33)).toEqual({
      loai: "TANG_VOT",
      batThuong: true,
      trangThaiGhi: "Đã ghi nhận",
      luongTieuThu: 31,
      tangBatThuong: true,
    });
  });

  it("không cảnh báo tăng vọt khi mức so sánh null hoặc bằng 0", () => {
    expect(phanLoaiChiSo(5000, 100, null).loai).toBe("BINH_THUONG");
    expect(phanLoaiChiSo(5000, 100, 0).loai).toBe("BINH_THUONG");
  });
});

describe("soSanhNoiLap và chonDongHoTiepTheo (spec 0018, AC-17)", () => {
  const dhA0101Dien: DongHo = { ...MAU_DONG_HO, maDongHo: "DH00000001", maCanHo: "A-0101", loaiDongHo: "Điện" };
  const dhA0102Nuoc: DongHo = { ...MAU_DONG_HO, maDongHo: "DH00000002", maCanHo: "A-0102", loaiDongHo: "Nước" };
  const dhKhuVuc: DongHo = {
    ...MAU_DONG_HO,
    maDongHo: "DH00000003",
    maCanHo: null,
    maKhuVuc: "KV-A-01",
    loaiDongHo: "Điện",
  };

  it("xếp căn hộ trước khu vực chung", () => {
    expect(soSanhNoiLap(dhA0101Dien, dhKhuVuc)).toBeLessThan(0);
    expect(soSanhNoiLap(dhKhuVuc, dhA0102Nuoc)).toBeGreaterThan(0);
  });

  it("chọn dòng ngay sau theo noiLap, quay vòng về đầu và trả null khi chỉ còn chính nó", () => {
    const danhSach = [dhA0101Dien, dhA0102Nuoc, dhKhuVuc];
    expect(chonDongHoTiepTheo(danhSach, dhA0101Dien)?.maDongHo).toBe("DH00000002");
    expect(chonDongHoTiepTheo(danhSach, dhKhuVuc)?.maDongHo).toBe("DH00000001");
    expect(chonDongHoTiepTheo([dhA0101Dien], dhA0101Dien)).toBeNull();
  });
});
