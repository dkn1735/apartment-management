"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ConfirmDialog } from "@/components/dialogs/confirm-dialog";
import { notifySuccess } from "@/components/feedback/notify";
import { Button } from "@/components/ui/button";
import { api, client } from "@/lib/api/api";
import { hienThiKhoaIp, NHAN_LOAI_CHAN_IP, type ChanIp } from "@/lib/chan-ip";
import { formatNgayGio } from "@/lib/format";

type GoChanIp = { daGo: boolean };

/**
 * Hộp thoại xác nhận gỡ chặn một IP (spec 0032, AC-13). Gọi `DELETE` với khóa IP gốc; `daGo` false vẫn là
 * thành công (IP đã hết chặn trong lúc xem). Lỗi giữ hộp thoại mở. Xong thì tải lại danh sách và báo `onXong`.
 */
export function GoChanIpDialog({ dong, onXong }: { dong: ChanIp; onXong: () => void }) {
  const queryClient = useQueryClient();
  const ip = hienThiKhoaIp(dong.khoaIp);
  const loai = NHAN_LOAI_CHAN_IP[dong.loai].toLowerCase();

  async function goChan() {
    const ketQua = await api<GoChanIp>(
      client.DELETE("/api/v1/ip-blocks/{loai}", {
        params: { path: { loai: dong.loai }, query: { khoaIp: dong.khoaIp } },
      }),
    );
    notifySuccess(ketQua.daGo ? `Đã gỡ chặn ${ip}` : "IP này không còn bị chặn");
    await queryClient.invalidateQueries({ queryKey: ["chan-ip"] });
    onXong();
  }

  return (
    <ConfirmDialog
      trigger={
        <Button type="button" variant="outline" size="sm" aria-label={`Gỡ chặn ${loai} cho ${ip}`}>
          Gỡ chặn
        </Button>
      }
      title="Gỡ chặn IP?"
      description={
        <>
          IP <strong>{ip}</strong> đang bị chặn {loai}, hết chặn lúc {formatNgayGio(dong.chanDen)}. Gỡ chặn thì người ở
          IP này {dong.loai === "DANG_NHAP" ? "đăng nhập" : "yêu cầu đặt lại mật khẩu"} được ngay.
        </>
      }
      confirmLabel="Gỡ chặn"
      onConfirm={goChan}
    />
  );
}
