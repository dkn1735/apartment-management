import { Building2, Wrench } from "lucide-react";
import { describe, expect, it } from "vitest";
import { duocVao, mucCuaDuongDan, nhomMenu } from "./menu";
import { MUC_CHUC_NANG, type MucChucNang } from "./muc-chuc-nang";

const tenNhom = (vaiTro: string[]) => nhomMenu(vaiTro).map((g) => [g.label, g.items.map((i) => i.label)]);

describe("nhomMenu (spec 0006, AC-10)", () => {
  it("BQL thấy nhóm Ban quản lý có Tòa nhà, Căn hộ, Khu vực chung, Hồ sơ cư trú, Chỉ số điện nước, Xác minh chỉ số, Biểu phí, Nhật ký hệ thống và Tài khoản", () => {
    expect(tenNhom(["BAN_QUAN_LY"])).toEqual([
      [undefined, ["Tổng quan", "Hồ sơ"]],
      [
        "Ban quản lý",
        [
          "Tòa nhà",
          "Căn hộ",
          "Khu vực chung",
          "Hồ sơ cư trú",
          "Chỉ số điện nước",
          "Xác minh chỉ số",
          "Biểu phí",
          "Nhật ký hệ thống",
          "Tài khoản",
        ],
      ],
    ]);
  });

  it("Kỹ thuật thấy Tòa nhà, Khu vực chung, Chỉ số điện nước và Ghi chỉ số (spec 0011, 0017, 0018)", () => {
    expect(tenNhom(["KY_THUAT"])).toEqual([
      [undefined, ["Tổng quan", "Hồ sơ"]],
      ["Kỹ thuật", ["Tòa nhà", "Khu vực chung", "Chỉ số điện nước", "Ghi chỉ số"]],
    ]);
  });

  it("Kế toán thấy Tòa nhà, Căn hộ, Tổng hợp chỉ số, Biểu phí, Ban hành biểu phí, Thông báo phí, Tính phí kỳ và Đối soát (spec 0020, 0023, 0024, 0025, 0027)", () => {
    expect(tenNhom(["KE_TOAN"])).toEqual([
      [undefined, ["Tổng quan", "Hồ sơ"]],
      [
        "Kế toán",
        [
          "Tòa nhà",
          "Căn hộ",
          "Tổng hợp chỉ số",
          "Biểu phí",
          "Ban hành biểu phí",
          "Thông báo phí",
          "Tính phí kỳ",
          "Đối soát",
        ],
      ],
    ]);
  });

  it("Admin thấy nhóm Quản trị viên có Nhật ký hệ thống, Tài khoản và IP bị chặn (spec 0032)", () => {
    expect(tenNhom(["QUAN_TRI_VIEN"])).toEqual([
      [undefined, ["Tổng quan", "Hồ sơ"]],
      ["Quản trị viên", ["Nhật ký hệ thống", "Tài khoản", "IP bị chặn"]],
    ]);
  });

  it("Cư dân thấy Căn hộ của tôi, Biểu phí và Phí của tôi (spec 0012, 0023, 0025)", () => {
    expect(tenNhom(["CU_DAN"])).toEqual([
      [undefined, ["Tổng quan", "Hồ sơ"]],
      ["Cư dân", ["Căn hộ của tôi", "Biểu phí", "Phí của tôi", "Yêu cầu hỗ trợ"]],
    ]);
  });

  it.each([[[]], [["VAI_TRO_LA"]]])("%j chỉ thấy nhóm đầu", (vaiTro) => {
    expect(tenNhom(vaiTro)).toEqual([[undefined, ["Tổng quan", "Hồ sơ"]]]);
  });

  it("hai vai trò: mục chỉ ở nhóm đứng trước, nhóm rỗng bị ẩn", () => {
    expect(tenNhom(["CU_DAN", "BAN_QUAN_TRI"])).toEqual([
      [undefined, ["Tổng quan", "Hồ sơ"]],
      ["Ban quản trị", ["Tòa nhà", "Căn hộ", "Biểu phí", "Thông báo phí", "Nhật ký hệ thống"]],
      ["Cư dân", ["Căn hộ của tôi", "Phí của tôi", "Yêu cầu hỗ trợ"]],
    ]);
  });

  it("không href nào trùng, kể cả khi nhiều vai trò cùng có mục", () => {
    const ma: MucChucNang[] = [
      { href: "/a", label: "A", vaiTro: ["BAN_QUAN_LY", "KE_TOAN"], sanSang: true, moTa: "a", icon: Building2 },
      { href: "/b", label: "B", vaiTro: ["KE_TOAN"], sanSang: true, moTa: "b", icon: Wrench },
      { href: "/c", label: "C", vaiTro: ["KE_TOAN"], sanSang: false },
    ];
    const nhom = nhomMenu(["KE_TOAN", "BAN_QUAN_LY"], ma);
    expect(nhom.map((g) => g.label)).toEqual([undefined, "Ban quản lý", "Kế toán"]);
    const hrefs = nhom.flatMap((g) => g.items.map((i) => i.href));
    expect(new Set(hrefs).size).toBe(hrefs.length);
    expect(hrefs).not.toContain("/c");
  });

  it("ma trận có 32 dòng, href không trùng", () => {
    expect(MUC_CHUC_NANG).toHaveLength(32);
    expect(new Set(MUC_CHUC_NANG.map((m) => m.href)).size).toBe(32);
  });
});

describe("mucCuaDuongDan, duocVao (AC-11)", () => {
  it.each([
    ["/toa-nha", "/toa-nha"],
    ["/toa-nha/abc", "/toa-nha"],
    ["/ho-so-cu-tru", "/ho-so-cu-tru"],
    ["/ho-so", undefined],
    ["/", undefined],
    ["/toa-nha-khac", undefined],
    ["/can-ho/A-0101", "/can-ho"],
    ["/can-ho-cua-toi/A-0101", "/can-ho-cua-toi"],
    ["/chi-so/ghi", "/chi-so/ghi"],
    ["/chi-so/xac-minh", "/chi-so/xac-minh"],
    ["/chi-so/tong-hop", "/chi-so/tong-hop"],
    ["/chi-so/DH00000001", "/chi-so"],
    ["/bieu-phi", "/bieu-phi"],
    ["/bieu-phi/ban-hanh", "/bieu-phi/ban-hanh"],
    ["/thong-bao-phi", "/thong-bao-phi"],
    ["/thong-bao-phi/tinh-phi", "/thong-bao-phi/tinh-phi"],
    ["/thong-bao-phi/TBP00000001", "/thong-bao-phi"],
    ["/phi-cua-toi", "/phi-cua-toi"],
    ["/phi-cua-toi/TBP00000001", "/phi-cua-toi"],
    ["/phi-cua-toi/ket-qua-thanh-toan", "/phi-cua-toi/ket-qua-thanh-toan"],
    ["/thanh-toan/gia-lap", "/thanh-toan/gia-lap"],
    ["/bien-nhan/GD00000001", "/bien-nhan"],
    ["/doi-soat", "/doi-soat"],
    ["/doi-soat/lap-phieu", "/doi-soat"],
    ["/doi-soat/phieu/PT00000001", "/doi-soat"],
  ])("%s khớp %s", (pathname, href) => {
    expect(mucCuaDuongDan(pathname)?.href).toBe(href);
  });

  it("được vào khi có ít nhất một vai trò của mục", () => {
    const toaNha = mucCuaDuongDan("/toa-nha")!;
    expect(duocVao(toaNha, ["CU_DAN", "KE_TOAN"])).toBe(true);
    expect(duocVao(toaNha, ["CU_DAN"])).toBe(false);
    expect(duocVao(toaNha, [])).toBe(false);

    const chiSo = mucCuaDuongDan("/chi-so")!;
    expect(duocVao(chiSo, ["BAN_QUAN_LY"])).toBe(true);
    expect(duocVao(chiSo, ["KY_THUAT"])).toBe(true);
    expect(duocVao(chiSo, ["KE_TOAN"])).toBe(false);
    expect(duocVao(chiSo, ["BAN_QUAN_TRI"])).toBe(false);
    expect(duocVao(chiSo, ["CU_DAN"])).toBe(false);

    const ghiChiSo = mucCuaDuongDan("/chi-so/ghi")!;
    expect(duocVao(ghiChiSo, ["KY_THUAT"])).toBe(true);
    expect(duocVao(ghiChiSo, ["BAN_QUAN_LY"])).toBe(false);

    const xacMinhChiSo = mucCuaDuongDan("/chi-so/xac-minh")!;
    expect(duocVao(xacMinhChiSo, ["BAN_QUAN_LY"])).toBe(true);
    expect(duocVao(xacMinhChiSo, ["KY_THUAT"])).toBe(false);

    const tongHopChiSo = mucCuaDuongDan("/chi-so/tong-hop")!;
    expect(duocVao(tongHopChiSo, ["KE_TOAN"])).toBe(true);
    expect(duocVao(tongHopChiSo, ["BAN_QUAN_LY"])).toBe(false);
    expect(duocVao(tongHopChiSo, ["KY_THUAT"])).toBe(false);

    const bieuPhi = mucCuaDuongDan("/bieu-phi")!;
    expect(duocVao(bieuPhi, ["BAN_QUAN_LY"])).toBe(true);
    expect(duocVao(bieuPhi, ["BAN_QUAN_TRI"])).toBe(true);
    expect(duocVao(bieuPhi, ["KE_TOAN"])).toBe(true);
    expect(duocVao(bieuPhi, ["CU_DAN"])).toBe(true);
    expect(duocVao(bieuPhi, ["KY_THUAT"])).toBe(false);

    const banHanhBieuPhi = mucCuaDuongDan("/bieu-phi/ban-hanh")!;
    expect(duocVao(banHanhBieuPhi, ["KE_TOAN"])).toBe(true);
    expect(duocVao(banHanhBieuPhi, ["BAN_QUAN_LY"])).toBe(false);
    expect(duocVao(banHanhBieuPhi, ["CU_DAN"])).toBe(false);

    const thongBaoPhi = mucCuaDuongDan("/thong-bao-phi")!;
    expect(duocVao(thongBaoPhi, ["KE_TOAN"])).toBe(true);
    expect(duocVao(thongBaoPhi, ["BAN_QUAN_TRI"])).toBe(true);
    expect(duocVao(thongBaoPhi, ["BAN_QUAN_LY"])).toBe(false);
    expect(duocVao(thongBaoPhi, ["CU_DAN"])).toBe(false);

    const tinhPhiKy = mucCuaDuongDan("/thong-bao-phi/tinh-phi")!;
    expect(duocVao(tinhPhiKy, ["KE_TOAN"])).toBe(true);
    expect(duocVao(tinhPhiKy, ["BAN_QUAN_TRI"])).toBe(false);
    expect(duocVao(tinhPhiKy, ["CU_DAN"])).toBe(false);

    const phiCuaToi = mucCuaDuongDan("/phi-cua-toi")!;
    expect(duocVao(phiCuaToi, ["CU_DAN"])).toBe(true);
    expect(duocVao(phiCuaToi, ["KE_TOAN"])).toBe(false);
    expect(duocVao(phiCuaToi, ["BAN_QUAN_TRI"])).toBe(false);

    const ketQuaThanhToan = mucCuaDuongDan("/phi-cua-toi/ket-qua-thanh-toan")!;
    expect(duocVao(ketQuaThanhToan, ["CU_DAN"])).toBe(true);
    expect(duocVao(ketQuaThanhToan, ["KE_TOAN"])).toBe(false);

    const giaLap = mucCuaDuongDan("/thanh-toan/gia-lap")!;
    expect(duocVao(giaLap, ["CU_DAN"])).toBe(true);
    expect(duocVao(giaLap, ["KE_TOAN"])).toBe(false);

    const bienNhan = mucCuaDuongDan("/bien-nhan/GD00000001")!;
    expect(duocVao(bienNhan, ["CU_DAN"])).toBe(true);
    expect(duocVao(bienNhan, ["KE_TOAN"])).toBe(true);
    expect(duocVao(bienNhan, ["BAN_QUAN_LY"])).toBe(false);
    expect(duocVao(bienNhan, ["BAN_QUAN_TRI"])).toBe(false);

    const doiSoat = mucCuaDuongDan("/doi-soat")!;
    expect(duocVao(doiSoat, ["KE_TOAN"])).toBe(true);
    expect(duocVao(doiSoat, ["BAN_QUAN_LY"])).toBe(false);
    expect(duocVao(doiSoat, ["BAN_QUAN_TRI"])).toBe(false);
    expect(duocVao(doiSoat, ["CU_DAN"])).toBe(false);
  });
});
