import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  duocGhiChiSo,
  duocSuaChiSo,
  guiGhiChiSo,
  guiSuaChiSo,
  layThongTinGhiChiSo,
  phanLoaiChiSo,
  thongBaoCanhBaoChiSo,
  toneTrangThaiGhi,
} from "./ghi-chi-so";

const clientMock = vi.hoisted(() => ({
  GET: vi.fn(),
  POST: vi.fn(),
  PUT: vi.fn(),
}));

vi.mock("@/lib/api/api", async (importOriginal) => {
  const actual = await importOriginal<typeof import("@/lib/api/api")>();
  return { ...actual, client: clientMock, api: (p: Promise<unknown>) => p };
});

beforeEach(() => {
  clientMock.GET.mockReset();
  clientMock.POST.mockReset();
  clientMock.PUT.mockReset();
});

describe("duocGhiChiSo và duocSuaChiSo (spec 0018, AC-11)", () => {
  // covers: AC-11
  it("chỉ KY_THUAT được ghi mới, còn KY_THUAT và BAN_QUAN_LY được sửa", () => {
    expect(duocGhiChiSo(["KY_THUAT"])).toBe(true);
    expect(duocGhiChiSo(["BAN_QUAN_LY"])).toBe(false);
    expect(duocGhiChiSo(["KE_TOAN", "CU_DAN"])).toBe(false);
    expect(duocGhiChiSo(undefined)).toBe(false);

    expect(duocSuaChiSo(["KY_THUAT"])).toBe(true);
    expect(duocSuaChiSo(["BAN_QUAN_LY"])).toBe(true);
    expect(duocSuaChiSo(["KE_TOAN"])).toBe(false);
    expect(duocSuaChiSo([])).toBe(false);
    expect(duocSuaChiSo(undefined)).toBe(false);
  });
});

describe("toneTrangThaiGhi và thongBaoCanhBaoChiSo (spec 0018, AC-16, AC-19)", () => {
  // covers: AC-19
  it("ánh xạ trạng thái ghi sang tone màu chính xác", () => {
    expect(toneTrangThaiGhi("Đã ghi nhận")).toBe("success");
    expect(toneTrangThaiGhi("Chờ xác minh ngoại lệ")).toBe("warning");
    expect(toneTrangThaiGhi("Chưa ghi nhận/Đồng hồ lỗi")).toBe("danger");
  });

  // covers: AC-16
  it("tạo câu cảnh báo đúng định dạng Việt Nam cho giảm, tăng vọt và null khi bình thường", () => {
    const giam = phanLoaiChiSo(1100, 1234.5, 10);
    expect(thongBaoCanhBaoChiSo(giam, 1234.5, 10)).toBe(
      "Chỉ số mới nhỏ hơn chỉ số kỳ trước (1.234,5). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.",
    );

    const tangVot = phanLoaiChiSo(131, 100, 10.33);
    expect(thongBaoCanhBaoChiSo(tangVot, 100, 10.33)).toBe(
      "Lượng tiêu thụ 31 cao hơn 3 lần mức trung bình (10,33). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.",
    );

    const binhThuong = phanLoaiChiSo(120, 100, 10);
    expect(thongBaoCanhBaoChiSo(binhThuong, 100, 10)).toBeNull();
  });
});

describe("API wrappers ghi và sửa chỉ số (spec 0018, AC-15, AC-16, AC-18)", () => {
  // covers: AC-15, AC-16, AC-18
  it("gọi đúng endpoint và tham số qua client", async () => {
    clientMock.GET.mockResolvedValue({ kyHienTai: "2026-11" });
    clientMock.POST.mockResolvedValue({ maBanGhi: "BG00000001" });
    clientMock.PUT.mockResolvedValue({ maBanGhi: "BG00000001" });

    await layThongTinGhiChiSo("DH00000001");
    expect(clientMock.GET).toHaveBeenCalledWith("/api/v1/meters/{meterId}/readings/previous", {
      params: { path: { meterId: "DH00000001" } },
    });

    await guiGhiChiSo({ maDongHo: "DH00000001", kyGhiChiSo: "2026-11", chiSoHienTai: 120 });
    expect(clientMock.POST).toHaveBeenCalledWith("/api/v1/meter-readings", {
      body: { maDongHo: "DH00000001", kyGhiChiSo: "2026-11", chiSoHienTai: 120 },
    });

    await guiSuaChiSo("BG00000001", { chiSoHienTai: 125, lyDo: "Gõ nhầm" });
    expect(clientMock.PUT).toHaveBeenCalledWith("/api/v1/meter-readings/{readingId}", {
      params: { path: { readingId: "BG00000001" } },
      body: { chiSoHienTai: 125, lyDo: "Gõ nhầm" },
    });
  });
});
