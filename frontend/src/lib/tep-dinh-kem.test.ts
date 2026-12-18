import { describe, expect, it } from "vitest";
import { dungLuongMb, phanLoaiTep, tenTaiVe } from "./tep-dinh-kem";

describe("phanLoaiTep (spec 0039, AC-13)", () => {
  it("image/* là ảnh, kể cả HEIC và GIF", () => {
    expect(phanLoaiTep({ type: "image/heic", name: "a.heic" })).toBe("anh");
    expect(phanLoaiTep({ type: "image/gif", name: "a.gif" })).toBe("anh");
  });

  it("chỉ video/mp4 và video/quicktime là video", () => {
    expect(phanLoaiTep({ type: "video/mp4", name: "a.mp4" })).toBe("video");
    expect(phanLoaiTep({ type: "video/quicktime", name: "a.mov" })).toBe("video");
    expect(phanLoaiTep({ type: "video/x-msvideo", name: "a.avi" })).toBeNull();
    expect(phanLoaiTep({ type: "application/pdf", name: "a.pdf" })).toBeNull();
  });

  it("kiểu rỗng thì xét đuôi viết thường", () => {
    expect(phanLoaiTep({ type: "", name: "IMG_1.HEIC" })).toBe("anh");
    expect(phanLoaiTep({ type: "", name: "x.JPEG" })).toBe("anh");
    expect(phanLoaiTep({ type: "", name: "clip.MOV" })).toBe("video");
    expect(phanLoaiTep({ type: "", name: "clip.mp4" })).toBe("video");
    expect(phanLoaiTep({ type: "", name: "clip.avi" })).toBeNull();
  });
});

describe("tiện ích hiển thị", () => {
  it("tên tải về theo mã và loại", () => {
    expect(tenTaiVe("TEP00000007", "video/quicktime")).toBe("tep-TEP00000007.mov");
    expect(tenTaiVe("TEP00000007", "video/mp4")).toBe("tep-TEP00000007.mp4");
    expect(tenTaiVe("TEP00000007", "image/jpeg")).toBe("tep-TEP00000007.jpg");
  });

  it("dung lượng MB làm tròn một chữ số", () => {
    expect(dungLuongMb(5 * 1_048_576)).toBe("5,0");
    expect(dungLuongMb(1_572_864)).toBe("1,5");
  });
});
