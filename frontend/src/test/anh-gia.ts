import { vi } from "vitest";

/** jsdom không có object URL; trả hàm giả để test kiểm việc tạo và thu hồi. */
export function gaLapObjectUrl() {
  let dem = 0;
  const tao = vi.fn((_blob: Blob) => `blob:anh-${++dem}`);
  const thuHoi = vi.fn((_url: string) => {});
  URL.createObjectURL = tao;
  URL.revokeObjectURL = thuHoi;
  return { tao, thuHoi };
}

export const tepAnh = (ten = "dong-ho.heic") => new File(["anh"], ten, { type: "image/jpeg" });

export const JPEG_DA_THU_NHO = new Blob(["jpeg"], { type: "image/jpeg" });
