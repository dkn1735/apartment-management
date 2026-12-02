import type { Metadata } from "next";
import { Suspense } from "react";
import { KetQuaThanhToanView } from "./ket-qua-thanh-toan-view";

export const metadata: Metadata = { title: "Kết quả thanh toán" };

/** Trang kết quả thanh toán trực tuyến sau khi quay về từ cổng (spec 0028, AC-20). */
export default function KetQuaThanhToanPage() {
  return (
    <Suspense>
      <KetQuaThanhToanView />
    </Suspense>
  );
}
