"use client";

import type { Ref } from "react";
import { ChonLoc, OTimKiem } from "@/components/data/bo-loc";
import { Button } from "@/components/ui/button";
import {
  LOC_CHUA_CO_HO_SO,
  LOC_CHUA_PHAN_CONG,
  TRANG_THAI,
  type ToaNhaTomTat,
  type TrangThaiTaiKhoan,
} from "@/lib/tai-khoan";
import { NHAN_VAI_TRO, THU_TU_VAI_TRO } from "@/lib/vai-tro";
import { OHienCuDanCu } from "./cu-dan-cu";

/** Bộ lọc nằm trên URL (spec 0008, AC-17; spec 0044, AC-6; spec 0047, AC-8); thiếu là không lọc. */
export const THAM_SO_LOC = [
  "q",
  "vaiTro",
  "trangThai",
  "maToaNha",
  "chuaCoHoSo",
  "maToaNhaPhuTrach",
  "chuaPhanCongToa",
  "hienCuDanCu",
] as const;
export type ThamSoLoc = (typeof THAM_SO_LOC)[number];
export type BoLoc = Partial<Record<ThamSoLoc, string>>;
type LuaChon = { value: string; label: string };
type CapNhatUrl = (doi: Record<string, string | undefined>, tuyChon?: { themLichSu?: boolean }) => void;

export function docBoLoc(searchParams: URLSearchParams): BoLoc {
  const boLoc: BoLoc = {};
  for (const ten of THAM_SO_LOC) {
    const giaTri = searchParams.get(ten);
    if (giaTri) boLoc[ten] = giaTri;
  }
  return boLoc;
}

/** Mọi tham số lọc về `undefined`, cùng `page`, cho nút "Xóa bộ lọc". */
const XOA_HET: Record<string, undefined> = Object.fromEntries([...THAM_SO_LOC, "page"].map((ten) => [ten, undefined]));

/**
 * Lựa chọn của một ô tòa (spec 0043, AC-6; spec 0044, AC-6, AC-8): các tòa theo thứ tự server trả, rồi lựa chọn tạm
 * cho mã trên URL không khớp đúng (phân biệt hoa thường) tòa nào, rồi lựa chọn đặc biệt cuối cùng. Đang lọc theo lựa
 * chọn đặc biệt thì không thêm lựa chọn tạm. Lựa chọn tạm chỉ có hậu tố khi danh sách đã tải xong.
 */
export function luaChonToa(
  toa: readonly ToaNhaTomTat[],
  daTai: boolean,
  ma: string | undefined,
  dangChonCuoi: boolean,
  cuoi: LuaChon,
): LuaChon[] {
  const luaChon: LuaChon[] = toa.map((t) => ({ value: t.maToaNha, label: t.tenToaNha }));
  if (ma && !dangChonCuoi && !luaChon.some((lc) => lc.value === ma)) {
    luaChon.push({ value: ma, label: daTai ? `${ma} (không có trong danh sách)` : ma });
  }
  luaChon.push(cuoi);
  return luaChon;
}

/** Ghi lựa chọn của ô Tòa (spec 0043, AC-4) lên URL; `undefined` là "Tất cả". */
export function chonToa(capNhatUrl: CapNhatUrl, giaTri: string | undefined) {
  capNhatUrl(
    {
      maToaNha: giaTri && giaTri !== LOC_CHUA_CO_HO_SO ? giaTri : undefined,
      chuaCoHoSo: giaTri === LOC_CHUA_CO_HO_SO ? "true" : undefined,
      page: undefined,
    },
    { themLichSu: true },
  );
}

function chonToaPhuTrach(capNhatUrl: CapNhatUrl, giaTri: string | undefined) {
  capNhatUrl(
    {
      maToaNhaPhuTrach: giaTri && giaTri !== LOC_CHUA_PHAN_CONG ? giaTri : undefined,
      chuaPhanCongToa: giaTri === LOC_CHUA_PHAN_CONG ? "true" : undefined,
      page: undefined,
    },
    { themLichSu: true },
  );
}

/** Bật hoặc tắt hiện cư dân cũ (spec 0047, AC-8). */
export function doiHienCuDanCu(capNhatUrl: CapNhatUrl, hien: boolean) {
  capNhatUrl({ hienCuDanCu: hien ? "true" : undefined, page: undefined }, { themLichSu: true });
}

export type BoLocTaiKhoanProps = {
  boLoc: BoLoc;
  /** `undefined` khi hồ sơ chưa tải xong: chưa hiện ô Vai trò, Tòa, Tòa phụ trách (spec 0043, AC-4; spec 0044, AC-6). */
  laAdmin: boolean | undefined;
  /** Tòa cho ô Tòa (Admin: `building-options`, BQL: tòa trong phạm vi) và ô Tòa phụ trách (chỉ Admin, cùng nguồn). */
  nguonToa: { toa: readonly ToaNhaTomTat[]; daTai: boolean };
  capNhatUrl: CapNhatUrl;
  oCuDanCuRef?: Ref<HTMLButtonElement>;
};

/**
 * Các ô lọc của danh sách tài khoản (spec 0008, 0043, 0044). BQL không có ô Vai trò và ô Tòa phụ trách. Ô Tòa phụ
 * trách của Admin dùng chung danh sách tòa với ô Tòa (spec 0044, AC-9).
 */
export function BoLocTaiKhoan({ boLoc, laAdmin, nguonToa, capNhatUrl, oCuDanCuRef }: BoLocTaiKhoanProps) {
  const daBietVaiTro = laAdmin !== undefined;
  const loc = (ten: ThamSoLoc, giaTri: string | undefined) =>
    capNhatUrl({ [ten]: giaTri || undefined, page: undefined }, { themLichSu: true });
  const dangLoc = THAM_SO_LOC.some((ten) => boLoc[ten]);
  const chuaCoHoSo = boLoc.chuaCoHoSo === "true";
  const chuaPhanCong = boLoc.chuaPhanCongToa === "true";

  return (
    <div
      role="search"
      aria-label="Lọc tài khoản"
      className="grid gap-4 rounded-md border bg-card p-4 sm:grid-cols-2 lg:grid-cols-4"
    >
      <OTimKiem
        nhan="Tìm tài khoản"
        goiY="Họ tên (gõ không dấu được), số điện thoại, email hoặc mã"
        className="sm:col-span-2 lg:col-span-1"
        giaTri={boLoc.q ?? ""}
        onTim={(q) => loc("q", q.trim())}
      />
      {laAdmin && (
        <ChonLoc
          nhan="Vai trò"
          giaTri={boLoc.vaiTro}
          tatCa="Tất cả vai trò"
          luaChon={THU_TU_VAI_TRO.map((v) => ({ value: v, label: NHAN_VAI_TRO[v] }))}
          onChon={(v) => loc("vaiTro", v)}
        />
      )}
      {daBietVaiTro && (
        <ChonLoc
          nhan="Tòa"
          giaTri={chuaCoHoSo ? LOC_CHUA_CO_HO_SO : boLoc.maToaNha}
          tatCa="Tất cả"
          luaChon={luaChonToa(nguonToa.toa, nguonToa.daTai, boLoc.maToaNha, chuaCoHoSo, {
            value: LOC_CHUA_CO_HO_SO,
            label: "Chưa có hồ sơ",
          })}
          onChon={(v) => chonToa(capNhatUrl, v)}
          goiY={laAdmin ? "Theo hồ sơ cư trú của cư dân" : undefined}
        />
      )}
      {laAdmin && (
        <ChonLoc
          nhan="Tòa phụ trách"
          giaTri={chuaPhanCong ? LOC_CHUA_PHAN_CONG : boLoc.maToaNhaPhuTrach}
          tatCa="Tất cả"
          luaChon={luaChonToa(nguonToa.toa, nguonToa.daTai, boLoc.maToaNhaPhuTrach, chuaPhanCong, {
            value: LOC_CHUA_PHAN_CONG,
            label: "Chưa được gán tòa",
          })}
          onChon={(v) => chonToaPhuTrach(capNhatUrl, v)}
          goiY="Theo phân công của nhân viên"
        />
      )}
      <ChonLoc
        nhan="Trạng thái"
        giaTri={boLoc.trangThai}
        tatCa="Tất cả trạng thái"
        luaChon={TRANG_THAI.map((t: TrangThaiTaiKhoan) => ({ value: t, label: t }))}
        onChon={(v) => loc("trangThai", v)}
      />
      {laAdmin === false && (
        <OHienCuDanCu
          ref={oCuDanCuRef}
          daChon={boLoc.hienCuDanCu === "true"}
          onDoi={(hien) => doiHienCuDanCu(capNhatUrl, hien)}
        />
      )}
      {dangLoc && (
        <div className="flex items-end">
          <Button type="button" variant="outline" onClick={() => capNhatUrl(XOA_HET, { themLichSu: true })}>
            Xóa bộ lọc
          </Button>
        </div>
      )}
    </div>
  );
}
