import type { Metadata } from "next";
import { Suspense } from "react";
import { XacMinhChiSoView } from "./xac-minh-chi-so-view";

export const metadata: Metadata = { title: "Xác minh chỉ số" };

/** Trang hàng đợi xác minh ngoại lệ và đồng hồ lỗi cho BQL (spec 0019, AC-14). Quyền vào trang do `ChanTrang` lo. */
export default function XacMinhChiSoPage() {
  return (
    <Suspense>
      <XacMinhChiSoView />
    </Suspense>
  );
}
