type NguonNgauNhien = Pick<Crypto, "getRandomValues"> & { randomUUID?: () => string };

/**
 * Sinh UUID v4 cho khóa chống trùng. `crypto.randomUUID` chỉ có trong secure context
 * (HTTPS hoặc localhost), còn `getRandomValues` có ở mọi trang, nên dùng nó làm dự phòng.
 * Không bao giờ trả giá trị cố định: hai yêu cầu khác nhau phải có hai khóa khác nhau.
 */
export function taoUuid(nguon: NguonNgauNhien = globalThis.crypto): string {
  if (typeof nguon.randomUUID === "function") {
    return nguon.randomUUID();
  }
  const b = nguon.getRandomValues(new Uint8Array(16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const hex = Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("");
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}
