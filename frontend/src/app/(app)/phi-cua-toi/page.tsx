import type { Metadata } from "next";
import { Suspense } from "react";
import { PhiCuaToiView } from "./phi-cua-toi-view";

export const metadata: Metadata = { title: "Phí của tôi" };

/** Trang tra cứu thông báo phí của cư dân (spec 0025, AC-18). Quyền vào trang do `ChanTrang` lo. */
export default function PhiCuaToiPage() {
  return (
    <Suspense>
      <PhiCuaToiView />
    </Suspense>
  );
}
