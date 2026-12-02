import type { Metadata } from "next";
import { BienNhanView } from "./bien-nhan-view";

export const metadata: Metadata = { title: "Biên nhận thanh toán" };

/** Trang biên nhận điện tử in được (spec 0028, AC-22). Quyền vào trang do `ChanTrang` lo. */
export default function BienNhanPage() {
  return <BienNhanView />;
}
