import type { Metadata } from "next";
import { PhieuThuView } from "./phieu-thu-view";

export const metadata: Metadata = { title: "Phiếu thu tiền mặt" };

/** Trang chi tiết phiếu thu tiền mặt in được (spec 0027, AC-23). Quyền vào trang do `ChanTrang` lo. */
export default function PhieuThuPage() {
  return <PhieuThuView />;
}
