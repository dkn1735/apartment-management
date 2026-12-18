import type { Metadata } from "next";
import { Suspense } from "react";
import { ChiTietPhieuView } from "./chi-tiet-phieu-view";

export const metadata: Metadata = { title: "Chi tiết phiếu hỗ trợ" };

/**
 * Chi tiết phiếu yêu cầu hỗ trợ cho cư dân, BQL và kỹ thuật (spec 0038, AC-12). Mục ẩn khỏi menu;
 * quyền vào trang theo mục `/phieu-ho-tro` của `ChanTrang`, phạm vi dữ liệu do backend quyết định.
 */
export default function ChiTietPhieuPage() {
  return (
    <Suspense>
      <ChiTietPhieuView />
    </Suspense>
  );
}
