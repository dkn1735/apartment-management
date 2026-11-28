import type { Metadata } from "next";
import { Suspense } from "react";
import { GhiChiSoView } from "./ghi-chi-so-view";

export const metadata: Metadata = { title: "Ghi chỉ số" };

/** Trang chọn đồng hồ để ghi chỉ số hằng tháng ngoài hiện trường (spec 0018, AC-14). Quyền vào trang do `ChanTrang` lo. */
export default function GhiChiSoPage() {
  return (
    <Suspense>
      <GhiChiSoView />
    </Suspense>
  );
}
