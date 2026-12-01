import type { Metadata } from "next";
import { Suspense } from "react";
import { ChiSoView } from "./chi-so-view";

export const metadata: Metadata = { title: "Chỉ số điện nước" };

/** Trang danh mục và quản lý đồng hồ điện nước (spec 0017, AC-17). Quyền vào trang do `ChanTrang` lo. */
export default function ChiSoPage() {
  return (
    <Suspense>
      <ChiSoView />
    </Suspense>
  );
}
