import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  duocXacMinhChiSo,
  guiBaoSuCo,
  guiXacMinhNgoaiLe,
  layHangDoiChiSo,
  luongNgoaiLe,
  parseGiaTriQuayVong,
} from "./xac-minh-chi-so";

const get = vi.hoisted(() => vi.fn());
const post = vi.hoisted(() => vi.fn());
const put = vi.hoisted(() => vi.fn());

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: { GET: get, POST: post, PUT: put }, api: (p: Promise<unknown>) => p };
});

beforeEach(() => {
  get.mockReset().mockResolvedValue({});
  post.mockReset().mockResolvedValue({});
  put.mockReset().mockResolvedValue({});
});

function thanDaGui(goi: typeof post) {
  return goi.mock.calls[0]?.[1]?.body;
}

describe("duocXacMinhChiSo (spec 0019, AC-14, AC-19)", () => {
  it("chỉ Ban quản lý được xác minh", () => {
    expect(duocXacMinhChiSo(["BAN_QUAN_LY"])).toBe(true);
    expect(duocXacMinhChiSo(["KY_THUAT", "KE_TOAN"])).toBe(false);
    expect(duocXacMinhChiSo(undefined)).toBe(false);
  });
});

describe("guiBaoSuCo (spec 0019, AC-3)", () => {
  const chung = { maDongHo: "DH00000001", kyGhiChiSo: "2026-11", ghiChu: "x", chiSoHienTai: 5 };

  it.each(["Đồng hồ hỏng", "Không tiếp cận được"] as const)("bỏ chiSoHienTai khi loại là %s", async (loaiSuCo) => {
    await guiBaoSuCo({ ...chung, loaiSuCo });
    expect(thanDaGui(post)).toStrictEqual({ maDongHo: "DH00000001", kyGhiChiSo: "2026-11", ghiChu: "x", loaiSuCo });
  });

  it("giữ chiSoHienTai khi đứt niêm phong", async () => {
    await guiBaoSuCo({ ...chung, loaiSuCo: "Đứt niêm phong" });
    expect(thanDaGui(post)).toStrictEqual({ ...chung, loaiSuCo: "Đứt niêm phong" });
  });
});

describe("guiXacMinhNgoaiLe (spec 0019, AC-6)", () => {
  const moiO = { giaTriQuayVong: 10000, chiSoCuoiCu: 120, chiSoDauMoi: 5, luongTieuThu: 3, ghiChuXacMinh: "x" };

  it("từ chối chỉ gửi kết quả và ghi chú, dù các ô còn giá trị", async () => {
    await guiXacMinhNgoaiLe("BG00000001", { ketQua: "TU_CHOI", loaiNgoaiLe: "Điều chỉnh", ...moiO });
    expect(thanDaGui(put)).toStrictEqual({ ketQua: "TU_CHOI", ghiChuXacMinh: "x" });
  });

  it.each([
    ["Chấp nhận số đọc", {}],
    ["Quay vòng số", { giaTriQuayVong: 10000 }],
    ["Thay đồng hồ", { chiSoCuoiCu: 120, chiSoDauMoi: 5 }],
    ["Điều chỉnh", { luongTieuThu: 3 }],
  ] as const)("duyệt %s chỉ gửi ô số của loại đó", async (loaiNgoaiLe, oSo) => {
    await guiXacMinhNgoaiLe("BG00000001", { ketQua: "DUYET", loaiNgoaiLe, ...moiO });
    expect(thanDaGui(put)).toStrictEqual({ ketQua: "DUYET", loaiNgoaiLe, ghiChuXacMinh: "x", ...oSo });
  });
});

describe("layHangDoiChiSo (spec 0019, AC-5, AC-14)", () => {
  it("gửi conLoi dạng chuỗi và bỏ trống khi không chọn", async () => {
    await layHangDoiChiSo({ conLoi: true, size: "1" });
    expect(get.mock.calls[0]?.[1]?.params.query).toMatchObject({ conLoi: "true", size: "1" });

    await layHangDoiChiSo({});
    expect(get.mock.calls[1]?.[1]?.params.query.conLoi).toBeUndefined();
  });
});

// Cùng bộ số với LuongNgoaiLeTest.java để bản TypeScript không lệch server
describe("luongNgoaiLe khớp server (spec 0019, AC-7, AC-15)", () => {
  it("in số kiểu Việt Nam trong câu lỗi giống server", () => {
    expect(luongNgoaiLe("Chấp nhận số đọc", 1000, 999.5).loi).toEqual([
      {
        field: "loaiNgoaiLe",
        message: "Chỉ số 999,5 nhỏ hơn chỉ số kỳ trước (1.000), không chấp nhận nguyên số được",
      },
    ]);
  });

  it("trả đủ cả hai lỗi quay vòng theo đúng thứ tự", () => {
    expect(luongNgoaiLe("Quay vòng số", 100, 100, { giaTriQuayVong: 100 }).loi).toEqual([
      { field: "loaiNgoaiLe", message: "Chỉ số 100 không nhỏ hơn chỉ số kỳ trước (100), không phải quay vòng số" },
      { field: "giaTriQuayVong", message: "Giá trị quay vòng phải lớn hơn chỉ số kỳ trước (100)" },
    ]);
  });

  it("chặn lượng vượt giới hạn với cùng câu, và nhận đúng bằng giới hạn", () => {
    expect(
      luongNgoaiLe("Thay đồng hồ", 0, 9_999_999_999.99, { chiSoCuoiCu: 9_999_999_999.99, chiSoDauMoi: 0 }).loi,
    ).toEqual([{ field: "loaiNgoaiLe", message: "Lượng tiêu thụ tính ra (19.999.999.999,98) vượt 9999999999,99" }]);
    expect(luongNgoaiLe("Quay vòng số", 0.01, 0, { giaTriQuayVong: 10_000_000_000 }).luong).toBe(9_999_999_999.99);
  });

  it("đúng bằng biên vẫn hợp lệ", () => {
    expect(luongNgoaiLe("Chấp nhận số đọc", 100, 100)).toEqual({ luong: 0, loi: [] });
    expect(luongNgoaiLe("Thay đồng hồ", 100, 30, { chiSoCuoiCu: 100, chiSoDauMoi: 30 })).toEqual({
      luong: 0,
      loi: [],
    });
    expect(luongNgoaiLe("Quay vòng số", 100, 40, { giaTriQuayVong: 100.01 })).toEqual({ luong: 40.01, loi: [] });
  });

  it("chưa nhập đủ ô thì chưa có lượng và chưa báo lỗi", () => {
    expect(luongNgoaiLe("Quay vòng số", 5000, 40)).toEqual({ luong: null, loi: [] });
    expect(luongNgoaiLe("Thay đồng hồ", 100, 30, { chiSoCuoiCu: 120 })).toEqual({ luong: null, loi: [] });
    expect(luongNgoaiLe("Điều chỉnh", 100, 30)).toEqual({ luong: null, loi: [] });
  });
});

describe("parseGiaTriQuayVong (spec 0019, AC-6)", () => {
  it("nhận số dương tới 10000000000 với tối đa 2 chữ số thập phân", () => {
    expect(parseGiaTriQuayVong("10000")).toBe(10000);
    expect(parseGiaTriQuayVong("10000000000")).toBe(10_000_000_000);
    expect(parseGiaTriQuayVong("1234,55")).toBe(1234.55);
  });

  it("từ chối 0, số âm, quá 10000000000 hoặc sai định dạng", () => {
    expect(parseGiaTriQuayVong("0")).toBeUndefined();
    expect(parseGiaTriQuayVong("-10")).toBeUndefined();
    expect(parseGiaTriQuayVong("10000000000.01")).toBeUndefined();
    expect(parseGiaTriQuayVong("1.234")).toBeUndefined();
  });
});

describe("luongNgoaiLe (spec 0019, AC-7, AC-15)", () => {
  it("Chấp nhận số đọc tính v - t và báo lỗi khi v < t", () => {
    expect(luongNgoaiLe("Chấp nhận số đọc", 100.25, 130.5)).toEqual({ luong: 30.25, loi: [] });
    const sai = luongNgoaiLe("Chấp nhận số đọc", 100, 95);
    expect(sai.luong).toBeNull();
    expect(sai.loi[0]).toMatchObject({ field: "loaiNgoaiLe" });
  });

  it("Quay vòng số tính giaTriQuayVong - t + v và kiểm v < t, giaTriQuayVong > t", () => {
    expect(luongNgoaiLe("Quay vòng số", 5000, 40, { giaTriQuayVong: 10000 })).toEqual({ luong: 5040, loi: [] });
    expect(luongNgoaiLe("Quay vòng số", 5000, 5000, { giaTriQuayVong: 10000 }).loi[0]?.field).toBe("loaiNgoaiLe");
    expect(luongNgoaiLe("Quay vòng số", 5000, 40, { giaTriQuayVong: 5000 }).loi[0]?.field).toBe("giaTriQuayVong");
  });

  it("Thay đồng hồ tính (chiSoCuoiCu - t) + (v - chiSoDauMoi) và kiểm điều kiện biên", () => {
    expect(luongNgoaiLe("Thay đồng hồ", 500, 35, { chiSoCuoiCu: 540.5, chiSoDauMoi: 10.25 })).toEqual({
      luong: 65.25,
      loi: [],
    });
    const saiCu = luongNgoaiLe("Thay đồng hồ", 500, 35, { chiSoCuoiCu: 499, chiSoDauMoi: 10 });
    expect(saiCu.luong).toBeNull();
    expect(saiCu.loi[0]?.field).toBe("chiSoCuoiCu");
    const saiMoi = luongNgoaiLe("Thay đồng hồ", 500, 35, { chiSoCuoiCu: 540, chiSoDauMoi: 36 });
    expect(saiMoi.luong).toBeNull();
    expect(saiMoi.loi[0]?.field).toBe("chiSoDauMoi");
  });

  it("Điều chỉnh trả đúng lượng nhập và chặn tổng vượt 9999999999.99", () => {
    expect(luongNgoaiLe("Điều chỉnh", 100, 90, { luongTieuThu: 12.5 })).toEqual({ luong: 12.5, loi: [] });
    const vuot = luongNgoaiLe("Thay đồng hồ", 10, 100, { chiSoCuoiCu: 9_999_999_999.99, chiSoDauMoi: 0 });
    expect(vuot.luong).toBeNull();
    expect(vuot.loi[0]).toMatchObject({ field: "loaiNgoaiLe" });
  });
});
