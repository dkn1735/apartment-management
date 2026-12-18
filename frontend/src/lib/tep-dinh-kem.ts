/** Luật chọn tệp đính kèm phiếu hỗ trợ ở phía trình duyệt (spec 0039, AC-13). Server vẫn là bên quyết định. */

export const TEP_TOI_DA = 5;
export const VIDEO_TOI_DA_BYTE = 20 * 1024 * 1024;

export const CAU_TEP = {
  SAI_LOAI: "Chỉ nhận ảnh JPEG, PNG hoặc video MP4, MOV.",
  VIDEO_QUA_LON: "Tệp quá lớn, tối đa 20MB.",
  QUA_NHIEU: "Mỗi phiếu đính tối đa 5 tệp.",
  SERVER_SAI_LOAI: "Chỉ nhận ảnh JPEG, PNG, WebP hoặc video MP4, MOV.",
  KHONG_GAN_DUOC: "Tệp đính kèm đã hết hạn hoặc không dùng được, vui lòng tải lại tệp.",
  DANG_TAI: "Đang tải tệp, vui lòng chờ.",
  CO_LOI: "Có tệp tải lỗi: hãy thử lại hoặc bỏ tệp đó.",
} as const;

export type LoaiTepChon = "anh" | "video";

const DUOI_ANH = [".jpg", ".jpeg", ".png", ".webp", ".heic"];
const DUOI_VIDEO = [".mp4", ".mov"];

function coDuoi(ten: string, danhSach: readonly string[]): boolean {
  const thuong = ten.toLowerCase();
  return danhSach.some((duoi) => thuong.endsWith(duoi));
}

/**
 * Phân loại một tệp vừa chọn, theo thứ tự: `image/*` là ảnh (kể cả HEIC, GIF); `video/mp4` hoặc
 * `video/quicktime` là video; kiểu rỗng thì xét đuôi tên. Còn lại là `null`, bị từ chối ngay.
 */
export function phanLoaiTep(tep: { type: string; name: string }): LoaiTepChon | null {
  if (tep.type.startsWith("image/")) return "anh";
  if (tep.type === "video/mp4" || tep.type === "video/quicktime") return "video";
  if (tep.type === "") {
    if (coDuoi(tep.name, DUOI_ANH)) return "anh";
    if (coDuoi(tep.name, DUOI_VIDEO)) return "video";
  }
  return null;
}

const DUOI_THEO_LOAI: Record<string, string> = {
  "image/jpeg": "jpg",
  "image/png": "png",
  "image/webp": "webp",
  "video/mp4": "mp4",
  "video/quicktime": "mov",
};

/** Tên tải về `tep-<maTep>.<đuôi>` (bảng đuôi giống `LoaiTep` của backend). */
export function tenTaiVe(maTep: string, loaiNoiDung: string): string {
  return `tep-${maTep}.${DUOI_THEO_LOAI[loaiNoiDung] ?? "bin"}`;
}

export function laVideo(loaiNoiDung: string): boolean {
  return loaiNoiDung.startsWith("video/");
}

/** Dung lượng theo MB, làm tròn một chữ số thập phân, dấu phẩy thập phân kiểu Việt Nam. */
export function dungLuongMb(byte: number): string {
  return (byte / 1_048_576).toLocaleString("vi-VN", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}
