"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ConfirmDialog } from "@/components/dialogs/confirm-dialog";
import { notifyHanhDong, notifyInfo, notifySuccess } from "@/components/feedback/notify";
import { Button } from "@/components/ui/button";
import { api, client } from "@/lib/api/api";
import { hienThiKhoaIp, khoaDong, NHAN_LOAI_CHAN_IP, type DemIp, type KetQuaXoaDemIp } from "@/lib/chan-ip";
import { formatNgayGio } from "@/lib/format";

/**
 * Hộp thoại xác nhận xóa bộ đếm của một IP đang đếm (spec 0034, AC-9, AC-10). Số liệu là của lần tải gần nhất; kết
 * quả của server là quyết định. Lỗi giữ hộp thoại mở. Mọi kết quả đều tải lại danh sách rồi báo `onXong`.
 */
export function XoaDemIpDialog({
  dong,
  onXong,
  moTabDangChan,
}: {
  dong: DemIp;
  onXong: () => void;
  moTabDangChan: (khoaIp: string) => void;
}) {
  const queryClient = useQueryClient();
  const ip = hienThiKhoaIp(dong.khoaIp);
  const loai = NHAN_LOAI_CHAN_IP[dong.loai].toLowerCase();

  async function xoa() {
    const { ketQua } = await api<{ ketQua: KetQuaXoaDemIp }>(
      client.DELETE("/api/v1/ip-counters/{loai}", {
        params: { path: { loai: dong.loai }, query: { khoaIp: dong.khoaIp } },
      }),
    );
    if (ketQua === "DA_XOA") notifySuccess(`Đã xóa bộ đếm của ${ip}`);
    else if (ketQua === "KHONG_CON_DEM") notifyInfo("IP này không còn đang đếm");
    else await queryClient.invalidateQueries({ queryKey: ["chan-ip"] });
    await queryClient.invalidateQueries({ queryKey: ["dem-ip"] });
    if (ketQua === "DANG_CHAN") {
      notifyHanhDong(`IP ${ip} vừa bị chặn ${loai}`, {
        id: `xoa-dem-dang-chan|${khoaDong(dong)}`,
        label: "Mở tab Đang chặn",
        onClick: () => moTabDangChan(dong.khoaIp),
      });
    }
    onXong();
  }

  return (
    <ConfirmDialog
      trigger={
        <Button type="button" variant="outline" size="sm" aria-label={`Xóa bộ đếm ${loai} cho ${ip}`}>
          Xóa bộ đếm
        </Button>
      }
      title="Xóa bộ đếm?"
      description={
        <>
          IP <strong>{ip}</strong>, loại {loai}: {dong.soLan} / {dong.nguong} lần, hết đếm lúc{" "}
          {formatNgayGio(dong.hetDemLuc)}. Chỉ xóa khi bạn biết đây là mạng tin cậy. Nếu IP này đang bị dò mật khẩu, xóa
          bộ đếm sẽ cho nó thêm lượt thử.
        </>
      }
      confirmLabel="Xóa bộ đếm"
      onConfirm={xoa}
    />
  );
}
