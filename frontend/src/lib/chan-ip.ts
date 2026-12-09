import type { components } from "@/lib/api/schema";

export type ChanIp = components["schemas"]["ChanIpResponse"];
export type LoaiChanIp = ChanIp["loai"];

/** Hai loại chặn theo IP, đúng mã backend (spec 0032). */
export const LOAI_CHAN_IP: readonly LoaiChanIp[] = ["DANG_NHAP", "QUEN_MAT_KHAU"];

export const NHAN_LOAI_CHAN_IP: Record<LoaiChanIp, string> = {
  DANG_NHAP: "Đăng nhập",
  QUEN_MAT_KHAU: "Quên mật khẩu",
};

/** Giá trị `loai` lạ trên URL bị bỏ qua, coi như Tất cả (spec 0032, AC-12). */
export function docLoaiChanIp(giaTri: string | null | undefined): LoaiChanIp | undefined {
  return LOAI_CHAN_IP.find((loai) => loai === giaTri);
}

/** Khóa IPv6 lưu là 8 nhóm kèm `/64`; IPv4 giữ nguyên. */
function laKhoaIpv6(khoaIp: string): boolean {
  return khoaIp.endsWith("/64") && khoaIp.includes(":");
}

/** Khóa IP có phải cả dải `/64` không (để hiện chữ phụ "cả dải /64"). */
export function laCaDai(khoaIp: string): boolean {
  return laKhoaIpv6(khoaIp);
}

/**
 * Dạng hiển thị của khóa IP (spec 0032, AC-12): IPv6 rút gọn theo RFC 5952, thay dãy nhóm `0` liên tiếp dài nhất
 * (ít nhất 2 nhóm, bằng nhau thì lấy dãy đầu) bằng `::`. API vẫn nhận khóa gốc, không nhận dạng này.
 */
export function hienThiKhoaIp(khoaIp: string): string {
  if (!laKhoaIpv6(khoaIp)) return khoaIp;
  const nhom = khoaIp.slice(0, -3).split(":");
  if (nhom.length !== 8) return khoaIp;
  let batDau = -1;
  let doDai = 0;
  for (let i = 0; i < nhom.length;) {
    if (nhom[i] !== "0") {
      i += 1;
      continue;
    }
    let j = i;
    while (j < nhom.length && nhom[j] === "0") j += 1;
    if (j - i > doDai) {
      batDau = i;
      doDai = j - i;
    }
    i = j;
  }
  if (doDai < 2) return khoaIp;
  const trai = nhom.slice(0, batDau).join(":");
  const phai = nhom.slice(batDau + doDai).join(":");
  return `${trai}::${phai}/64`;
}

/** "Còn lại" theo phút, làm tròn lên, nhỏ nhất 1 (spec 0032, AC-12). */
export function phutConLai(conLaiGiay: number): number {
  return Math.max(1, Math.ceil(conLaiGiay / 60));
}

/** Khóa React của một dòng; một khóa IP có thể có hai dòng, mỗi loại một dòng (AC-14). */
export function khoaDong(dong: Pick<ChanIp, "loai" | "khoaIp">): string {
  return `${dong.loai}|${dong.khoaIp}`;
}

/** Một dòng IP đang đếm, chưa bị chặn (spec 0033). */
export type DemIp = components["schemas"]["DemIpResponse"];

/** Kết quả xóa bộ đếm của một IP (spec 0034). */
export type KetQuaXoaDemIp = components["schemas"]["XoaDemIpResponse"]["ketQua"];

export type CheDo = "dang-chan" | "dang-dem";

/** Tab đang mở theo tham số `che-do`; không có hoặc giá trị lạ là "Đang chặn" (spec 0033, AC-8). */
export function docCheDo(giaTri: string | null | undefined): CheDo {
  return giaTri === "dang-dem" ? "dang-dem" : "dang-chan";
}
