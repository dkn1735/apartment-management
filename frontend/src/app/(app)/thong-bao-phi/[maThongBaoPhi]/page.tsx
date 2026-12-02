import type { Metadata } from "next";
import { Suspense } from "react";
import { ChiTietThongBaoPhiView } from "./chi-tiet-thong-bao-phi-view";

export const metadata: Metadata = { title: "Chi tiết thông báo phí" };

/** Trang chi tiết một thông báo phí (spec 0024, AC-23). Quyền vào trang theo `/thong-bao-phi` của `ChanTrang`. */
export default function ChiTietThongBaoPhiPage() {
  return (
    <Suspense>
      <ChiTietThongBaoPhiView />
    </Suspense>
  );
}
