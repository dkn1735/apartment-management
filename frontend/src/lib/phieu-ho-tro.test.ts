import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { batDauDangXuat, resetRefreshState } from "./api/refresh";
import { doDaiChu, guiPhieuSchema, TaiTepBiHuy, taiTepPhieuHoTro, toneTrangThaiPhieu } from "./phieu-ho-tro";

const HOP_LE = {
  maCanHo: "A-0101",
  phanLoaiSuCo: "Kỹ thuật",
  tieuDe: "Hỏng bóng đèn",
  moTaChiTiet: "Bóng đèn hành lang bị hỏng",
  viTri: "",
};

function loi(giaTri: Partial<typeof HOP_LE>) {
  const kq = guiPhieuSchema.safeParse({ ...HOP_LE, ...giaTri });
  return kq.success ? {} : Object.fromEntries(kq.error.issues.map((i) => [String(i.path[0]), i.message]));
}

describe("guiPhieuSchema (spec 0038, AC-2, AC-11)", () => {
  it("nhận dữ liệu hợp lệ, vị trí để trống", () => {
    expect(guiPhieuSchema.safeParse(HOP_LE).success).toBe(true);
  });

  it("dùng đúng câu báo cố định của backend", () => {
    expect(loi({ maCanHo: "" })).toEqual({ maCanHo: "Vui lòng chọn căn hộ" });
    expect(loi({ phanLoaiSuCo: "Khác" })).toEqual({ phanLoaiSuCo: "Vui lòng chọn phân loại hợp lệ" });
    expect(loi({ tieuDe: "   " })).toEqual({ tieuDe: "Vui lòng nhập tiêu đề" });
    expect(loi({ tieuDe: "abcd" })).toEqual({ tieuDe: "Tiêu đề dài từ 5 đến 200 ký tự" });
    expect(loi({ tieuDe: "a".repeat(201) })).toEqual({ tieuDe: "Tiêu đề dài từ 5 đến 200 ký tự" });
    expect(loi({ moTaChiTiet: "" })).toEqual({ moTaChiTiet: "Vui lòng nhập mô tả" });
    expect(loi({ moTaChiTiet: "ngắn" })).toEqual({ moTaChiTiet: "Mô tả dài từ 10 đến 4000 ký tự" });
    expect(loi({ viTri: "x".repeat(201) })).toEqual({ viTri: "Vị trí dài tối đa 200 ký tự" });
  });

  it("đếm theo code point, không theo đơn vị UTF-16", () => {
    expect(doDaiChu("😀😀😀😀😀")).toBe(5);
    expect(loi({ tieuDe: "😀😀😀😀😀" })).toEqual({});
  });
});

describe("toneTrangThaiPhieu", () => {
  it("ánh xạ trạng thái sang tông màu", () => {
    expect(toneTrangThaiPhieu("Chờ tiếp nhận")).toBe("warning");
    expect(toneTrangThaiPhieu("Đang xử lý")).toBe("info");
    expect(toneTrangThaiPhieu("Đã hoàn thành")).toBe("success");
    expect(toneTrangThaiPhieu("Từ chối tiếp nhận")).toBe("danger");
    expect(toneTrangThaiPhieu("Tạm hoãn / Chờ vật tư")).toBe("neutral");
  });
});

describe("taiTepPhieuHoTro (spec 0039, AC-12)", () => {
  class XhrGia {
    static danhSach: XhrGia[] = [];
    method = "";
    url = "";
    headers: Record<string, string> = {};
    body: FormData | null = null;
    upload: { onprogress: ((e: { lengthComputable: boolean; loaded: number; total: number }) => void) | null } = {
      onprogress: null,
    };
    onload: (() => void) | null = null;
    onerror: (() => void) | null = null;
    ontimeout: (() => void) | null = null;
    onabort: (() => void) | null = null;
    status = 0;
    responseText = "";
    phanHoi: Record<string, string> = {};
    abort = vi.fn(() => this.onabort?.());
    constructor() {
      XhrGia.danhSach.push(this);
    }
    open(method: string, url: string) {
      this.method = method;
      this.url = url;
    }
    setRequestHeader(ten: string, giaTri: string) {
      this.headers[ten] = giaTri;
    }
    getResponseHeader(ten: string) {
      return this.phanHoi[ten] ?? null;
    }
    send(body: FormData) {
      this.body = body;
    }
    traLoi(status: number, body: unknown) {
      this.status = status;
      this.responseText = typeof body === "string" ? body : JSON.stringify(body);
      this.onload?.();
    }
  }

  const TEP = new Blob(["mp4"], { type: "video/mp4" });
  const THANH_CONG = { success: true, data: { maTep: "TLT00000001", loaiNoiDung: "video/mp4", dungLuongByte: 3 } };
  const HET_PHIEN = { errorCode: "UNAUTHENTICATED", message: "x" };

  beforeEach(() => {
    XhrGia.danhSach = [];
    vi.stubGlobal("XMLHttpRequest", XhrGia);
    resetRefreshState();
  });
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("gửi multipart có header chống CSRF, báo phần trăm và trả data", async () => {
    const tienTrinh: number[] = [];
    const ketQua = taiTepPhieuHoTro(TEP, "clip.mp4", { onTienTrinh: (p) => tienTrinh.push(p) });
    const xhr = XhrGia.danhSach[0]!;
    expect(xhr.method).toBe("POST");
    expect(xhr.url).toBe("/api/v1/support-tickets/upload-attachment");
    expect(xhr.headers["X-Requested-With"]).toBe("XMLHttpRequest");
    expect((xhr.body!.get("tep") as File).name).toBe("clip.mp4");
    xhr.upload.onprogress?.({ lengthComputable: true, loaded: 1, total: 4 });
    xhr.upload.onprogress?.({ lengthComputable: false, loaded: 2, total: 0 });
    xhr.upload.onprogress?.({ lengthComputable: true, loaded: 4, total: 4 });
    xhr.traLoi(201, THANH_CONG);

    await expect(ketQua).resolves.toMatchObject({ maTep: "TLT00000001" });
    expect(tienTrinh).toEqual([25, 100]);
  });

  it("lỗi có vỏ bọc thành ApiError theo errorCode, giữ requestId và Retry-After", async () => {
    const ketQua = taiTepPhieuHoTro(TEP, "clip.mp4");
    const xhr = XhrGia.danhSach[0]!;
    xhr.phanHoi = { "Retry-After": "30", "X-Request-Id": "r-1" };
    xhr.traLoi(429, { errorCode: "TEP_QUA_NHIEU_CHUA_GAN", message: "nhiều quá" });

    await expect(ketQua).rejects.toMatchObject({
      status: 429,
      errorCode: "TEP_QUA_NHIEU_CHUA_GAN",
      requestId: "r-1",
      retryAfter: 30,
    });
  });

  it("body không phải vỏ bọc hoặc mất mạng thành BACKEND_UNAVAILABLE", async () => {
    const khongVoBoc = taiTepPhieuHoTro(TEP, "a.mp4");
    XhrGia.danhSach[0]!.traLoi(502, "<html>Bad gateway</html>");
    await expect(khongVoBoc).rejects.toMatchObject({ errorCode: "BACKEND_UNAVAILABLE", status: 502 });

    const matMang = taiTepPhieuHoTro(TEP, "a.mp4");
    XhrGia.danhSach[1]!.onerror?.();
    await expect(matMang).rejects.toMatchObject({ errorCode: "BACKEND_UNAVAILABLE", status: 0 });
  });

  it("gặp 401 UNAUTHENTICATED thì làm mới phiên rồi gửi lại nguyên body một lần", async () => {
    const fetchGia = vi.fn().mockResolvedValue(new Response("{}", { status: 200 }));
    vi.stubGlobal("fetch", fetchGia);
    const ketQua = taiTepPhieuHoTro(TEP, "clip.mp4");
    XhrGia.danhSach[0]!.traLoi(401, HET_PHIEN);
    await vi.waitFor(() => expect(XhrGia.danhSach).toHaveLength(2));
    expect(fetchGia).toHaveBeenCalledTimes(1);
    expect((fetchGia.mock.calls[0]![0] as Request).url).toContain("/api/v1/auth/refresh-token");
    const lai = XhrGia.danhSach[1]!;
    expect((lai.body!.get("tep") as File).name).toBe("clip.mp4");
    lai.traLoi(201, THANH_CONG);

    await expect(ketQua).resolves.toMatchObject({ maTep: "TLT00000001" });
  });

  it("làm mới thất bại thì ném lỗi của response làm mới, không gửi lại", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response(JSON.stringify({ errorCode: "AUTH_REFRESH_INVALID", message: "hết phiên" }), { status: 401 }),
        ),
    );
    const ketQua = taiTepPhieuHoTro(TEP, "clip.mp4");
    XhrGia.danhSach[0]!.traLoi(401, HET_PHIEN);

    await expect(ketQua).rejects.toMatchObject({ errorCode: "AUTH_REFRESH_INVALID", status: 401 });
    expect(XhrGia.danhSach).toHaveLength(1);
  });

  it("401 mà không phải UNAUTHENTICATED, hoặc đang đăng xuất, thì không làm mới", async () => {
    const fetchGia = vi.fn();
    vi.stubGlobal("fetch", fetchGia);
    const khac = taiTepPhieuHoTro(TEP, "a.mp4");
    XhrGia.danhSach[0]!.traLoi(401, { errorCode: "AUTH_ACCOUNT_LOCKED", message: "x" });
    await expect(khac).rejects.toMatchObject({ errorCode: "AUTH_ACCOUNT_LOCKED" });

    batDauDangXuat();
    const dangXuat = taiTepPhieuHoTro(TEP, "a.mp4");
    XhrGia.danhSach[1]!.traLoi(401, HET_PHIEN);
    await expect(dangXuat).rejects.toMatchObject({ errorCode: "UNAUTHENTICATED" });
    expect(fetchGia).not.toHaveBeenCalled();
  });

  it("hủy thì abort XHR và từ chối bằng TaiTepBiHuy", async () => {
    const dieuKhien = new AbortController();
    const ketQua = taiTepPhieuHoTro(TEP, "a.mp4", { signal: dieuKhien.signal });
    dieuKhien.abort();

    await expect(ketQua).rejects.toBeInstanceOf(TaiTepBiHuy);
    expect(XhrGia.danhSach[0]!.abort).toHaveBeenCalled();
  });

  it("hủy trong lúc chờ làm mới thì không gửi lại", async () => {
    let xongLamMoi!: (r: Response) => void;
    vi.stubGlobal("fetch", vi.fn().mockReturnValue(new Promise<Response>((resolve) => (xongLamMoi = resolve))));
    const dieuKhien = new AbortController();
    const ketQua = taiTepPhieuHoTro(TEP, "a.mp4", { signal: dieuKhien.signal });
    XhrGia.danhSach[0]!.traLoi(401, HET_PHIEN);
    await vi.waitFor(() => expect(xongLamMoi).toBeDefined());
    dieuKhien.abort();
    xongLamMoi(new Response("{}", { status: 200 }));

    await expect(ketQua).rejects.toBeInstanceOf(TaiTepBiHuy);
    expect(XhrGia.danhSach).toHaveLength(1);
  });
});
