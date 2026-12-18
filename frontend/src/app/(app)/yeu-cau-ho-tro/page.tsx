import type { Metadata } from "next";
import { Suspense } from "react";
import { DanhSachPhieuView } from "./danh-sach-phieu-view";

export const metadata: Metadata = { title: "Yêu cầu hỗ trợ" };

/** Danh sách phiếu yêu cầu hỗ trợ của căn cư dân đang ở (spec 0038, AC-10). Quyền vào trang do `ChanTrang` lo. */
export default function YeuCauHoTroPage() {
  return (
    <Suspense>
      <DanhSachPhieuView />
    </Suspense>
  );
}
