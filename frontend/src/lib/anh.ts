/** Thu nhỏ ảnh ngay trên máy trước khi tải lên (spec 0021, AC-12). */

export const CANH_DAI_TOI_DA = 2000;
export const ANH_TOI_DA_BYTE = 10 * 1024 * 1024;
const CHAT_LUONG_JPEG = 0.85;

export const CAU_LOI_ANH = {
  KHONG_DOC_DUOC: "Không đọc được ảnh này. Hãy chụp lại hoặc chọn ảnh JPEG, PNG.",
  QUA_LON: "Ảnh quá lớn, tối đa 10MB.",
} as const;

export class LoiXuLyAnh extends Error {
  constructor(readonly lyDo: keyof typeof CAU_LOI_ANH) {
    super(CAU_LOI_ANH[lyDo]);
    this.name = "LoiXuLyAnh";
  }
}

/**
 * Vẽ lại ảnh lên canvas (đúng hướng chụp, cạnh dài tối đa 2000 px) rồi xuất JPEG. Việc vẽ lại bỏ hết
 * EXIF, kể cả vị trí GPS.
 */
export async function thuNhoAnh(tep: Blob): Promise<Blob> {
  let anh: ImageBitmap;
  try {
    anh = await createImageBitmap(tep, { imageOrientation: "from-image" });
  } catch {
    throw new LoiXuLyAnh("KHONG_DOC_DUOC");
  }
  try {
    const tiLe = Math.min(1, CANH_DAI_TOI_DA / Math.max(anh.width, anh.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.max(1, Math.round(anh.width * tiLe));
    canvas.height = Math.max(1, Math.round(anh.height * tiLe));
    const ve = canvas.getContext("2d");
    if (!ve) throw new LoiXuLyAnh("KHONG_DOC_DUOC");
    // JPEG không có nền trong suốt: tô trắng để PNG trong suốt không thành nền đen
    ve.fillStyle = "white";
    ve.fillRect(0, 0, canvas.width, canvas.height);
    ve.drawImage(anh, 0, 0, canvas.width, canvas.height);
    const ketQua = await new Promise<Blob | null>((xong) => canvas.toBlob(xong, "image/jpeg", CHAT_LUONG_JPEG));
    if (!ketQua) throw new LoiXuLyAnh("KHONG_DOC_DUOC");
    if (ketQua.size > ANH_TOI_DA_BYTE) throw new LoiXuLyAnh("QUA_LON");
    return ketQua;
  } finally {
    anh.close();
  }
}

/** Tên gốc đổi đuôi thành `.jpg`, vì nội dung gửi đi luôn là JPEG. */
export function tenTepJpg(tenGoc: string): string {
  const khongDuoi = tenGoc.replace(/\.[^./\\]*$/, "");
  return `${khongDuoi || "anh"}.jpg`;
}
