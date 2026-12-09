import type { Metadata } from "next";
import { Suspense } from "react";
import { ChanIpView } from "./chan-ip-view";

export const metadata: Metadata = { title: "IP bị chặn" };

/** Trang IP bị chặn (spec 0032, 0033; tính năng 34, 35). Quyền vào trang do `ChanTrang` của layout lo. */
export default function ChanIpPage() {
  return (
    <Suspense>
      <ChanIpView />
    </Suspense>
  );
}
