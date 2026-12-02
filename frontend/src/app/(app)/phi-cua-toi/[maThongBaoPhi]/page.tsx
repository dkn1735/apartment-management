import type { Metadata } from "next";
import { Suspense } from "react";
import { ChiTietThongBaoPhiView } from "../../thong-bao-phi/[maThongBaoPhi]/chi-tiet-thong-bao-phi-view";

export const metadata: Metadata = { title: "Chi tiết thông báo phí" };

/** Trang chi tiết thông báo phí của cư dân (spec 0025, AC-19). Quyền vào trang theo `/phi-cua-toi` của `ChanTrang`. */
export default function ChiTietPhiCuaToiPage() {
  return (
    <Suspense>
      <ChiTietThongBaoPhiView cheDo="cu-dan" />
    </Suspense>
  );
}
