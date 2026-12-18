import type { Metadata } from "next";
import { GuiPhieuView } from "./gui-phieu-view";

export const metadata: Metadata = { title: "Gửi phiếu yêu cầu hỗ trợ" };

/** Trang gửi phiếu yêu cầu hỗ trợ của cư dân (spec 0038, AC-11). Quyền vào trang do `ChanTrang` lo. */
export default function GuiPhieuPage() {
  return <GuiPhieuView />;
}
