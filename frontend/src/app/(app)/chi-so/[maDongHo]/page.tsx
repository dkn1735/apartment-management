import type { Metadata } from "next";
import { Suspense } from "react";
import { ChiTietGhiChiSoView } from "./chi-tiet-ghi-chi-so-view";

export const metadata: Metadata = { title: "Ghi chỉ số đồng hồ" };

/** Trang ghi và sửa chỉ số một đồng hồ (spec 0018, AC-15, AC-16, AC-17). Quyền vào trang theo `/chi-so` của `ChanTrang`. */
export default function ChiTietGhiChiSoPage() {
  return (
    <Suspense>
      <ChiTietGhiChiSoView />
    </Suspense>
  );
}
