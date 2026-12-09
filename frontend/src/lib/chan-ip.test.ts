import { describe, expect, it } from "vitest";
import { docLoaiChanIp, hienThiKhoaIp, khoaDong, laCaDai, phutConLai } from "./chan-ip";

describe("hienThiKhoaIp", () => {
  it.each([
    ["0:0:0:0:0:0:0:0/64", "::/64"],
    ["1:0:0:0:0:0:0:0/64", "1::/64"],
    ["2001:0:0:2:0:0:0:0/64", "2001:0:0:2::/64"],
    ["2001:db8:1:2:0:0:0:0/64", "2001:db8:1:2::/64"],
  ])("rút gọn %s thành %s", (goc, hienThi) => {
    expect(hienThiKhoaIp(goc)).toBe(hienThi);
  });

  it("lấy dãy đầu khi hai dãy dài bằng nhau", () => {
    expect(hienThiKhoaIp("1:0:0:2:0:0:3:4/64")).toBe("1::2:0:0:3:4/64");
  });

  it("không rút một nhóm 0 đơn", () => {
    expect(hienThiKhoaIp("1:2:3:4:5:6:0:8/64")).toBe("1:2:3:4:5:6:0:8/64");
  });

  it("giữ nguyên IPv4", () => {
    expect(hienThiKhoaIp("203.0.113.7")).toBe("203.0.113.7");
  });
});

describe("tiện ích khác", () => {
  it("laCaDai chỉ đúng với IPv6 /64", () => {
    expect(laCaDai("2001:db8:1:2:0:0:0:0/64")).toBe(true);
    expect(laCaDai("203.0.113.7")).toBe(false);
  });

  it("phutConLai làm tròn lên, nhỏ nhất 1", () => {
    expect(phutConLai(900)).toBe(15);
    expect(phutConLai(901)).toBe(16);
    expect(phutConLai(1)).toBe(1);
  });

  it("docLoaiChanIp bỏ giá trị lạ", () => {
    expect(docLoaiChanIp("DANG_NHAP")).toBe("DANG_NHAP");
    expect(docLoaiChanIp("ABC")).toBeUndefined();
    expect(docLoaiChanIp(null)).toBeUndefined();
  });

  it("khoaDong gộp loại và khóa IP", () => {
    expect(khoaDong({ loai: "DANG_NHAP", khoaIp: "1.2.3.4" })).toBe("DANG_NHAP|1.2.3.4");
  });
});
