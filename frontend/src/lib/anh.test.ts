import { afterEach, describe, expect, it, vi } from "vitest";
import { tenTepJpg, thuNhoAnh } from "./anh";

function gaLap(rong: number, cao: number, ketQua: Blob | null = new Blob(["x"], { type: "image/jpeg" })) {
  const anh = { width: rong, height: cao, close: vi.fn() };
  const giaiMa = vi.fn(() => Promise.resolve(anh));
  vi.stubGlobal("createImageBitmap", giaiMa);
  const ve = { fillStyle: "", fillRect: vi.fn(), drawImage: vi.fn() };
  const kichThuoc: [number, number][] = [];
  vi.spyOn(HTMLCanvasElement.prototype, "getContext").mockReturnValue(ve as unknown as never);
  const toBlob = vi.spyOn(HTMLCanvasElement.prototype, "toBlob").mockImplementation(function (
    this: HTMLCanvasElement,
    xong,
  ) {
    kichThuoc.push([this.width, this.height]);
    xong(ketQua);
  });
  return { anh, giaiMa, toBlob, kichThuoc };
}

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("thuNhoAnh (spec 0021, AC-12)", () => {
  it("cạnh dài về 2000 px, đúng hướng chụp, xuất JPEG 0.85", async () => {
    const { anh, giaiMa, toBlob, kichThuoc } = gaLap(4000, 3000);
    const tep = new Blob(["goc"]);
    await thuNhoAnh(tep);
    expect(giaiMa).toHaveBeenCalledWith(tep, { imageOrientation: "from-image" });
    expect(kichThuoc).toEqual([[2000, 1500]]);
    expect(toBlob).toHaveBeenCalledWith(expect.any(Function), "image/jpeg", 0.85);
    expect(anh.close).toHaveBeenCalled();
  });

  it("ảnh nhỏ giữ nguyên cỡ", async () => {
    const { kichThuoc } = gaLap(800, 600);
    await thuNhoAnh(new Blob(["goc"]));
    expect(kichThuoc).toEqual([[800, 600]]);
  });

  it("không giải mã được thì báo không đọc được", async () => {
    vi.stubGlobal("createImageBitmap", () => Promise.reject(new Error("heic")));
    await expect(thuNhoAnh(new Blob(["x"]))).rejects.toThrow("Không đọc được ảnh này");
  });

  it("sau khi thu nhỏ vẫn hơn 10 MB thì báo quá lớn", async () => {
    gaLap(100, 100, { size: 10 * 1024 * 1024 + 1 } as Blob);
    await expect(thuNhoAnh(new Blob(["x"]))).rejects.toThrow("Ảnh quá lớn, tối đa 10MB.");
  });

  it.each([
    ["IMG_001.HEIC", "IMG_001.jpg"],
    ["a.b.png", "a.b.jpg"],
    ["khong-duoi", "khong-duoi.jpg"],
    [".png", "anh.jpg"],
  ])("tên %s thành %s", (goc, moi) => {
    expect(tenTepJpg(goc)).toBe(moi);
  });
});
