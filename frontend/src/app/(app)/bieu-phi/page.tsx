import type { Metadata } from "next";
import { Suspense } from "react";
import { BieuPhiView } from "./bieu-phi-view";

export const metadata: Metadata = { title: "Biểu phí dịch vụ" };

/** Trang danh mục biểu phí dịch vụ (spec 0023, AC-13, AC-14). Quyền vào trang do `ChanTrang` lo. */
export default function BieuPhiPage() {
  return (
    <Suspense>
      <BieuPhiView />
    </Suspense>
  );
}
