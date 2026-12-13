"use client";

import { CircleAlert, RotateCcw } from "lucide-react";
import { useEffect, useId, useRef, useState, type RefObject } from "react";
import { notifySuccess } from "@/components/feedback/notify";
import { Alert, AlertDescription } from "@/components/ui/alert";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import { Field, FieldContent, FieldDescription, FieldLabel } from "@/components/ui/field";
import { Skeleton } from "@/components/ui/skeleton";
import { Switch } from "@/components/ui/switch";
import { ApiError } from "@/lib/api/api";
import {
  useDoiTuyChonCanhBaoIp,
  useTuyChonCanhBaoIp,
  type DoiTuyChonCanhBaoIp,
  type TuyChonCanhBaoIp,
} from "@/lib/canh-bao-ip";

/** Neo của khối, đúng link ở chân thư cảnh báo (spec 0036, AC-10). */
export const ID_TIEU_DE_CANH_BAO_IP = "ho-so-canh-bao-ip";

const KHONG_CON_QUYEN = "Bạn không còn quyền Quản trị viên.";

function laKhongConQuyen(error: unknown): boolean {
  return error instanceof ApiError && error.errorCode === "FORBIDDEN";
}

/** Nội dung khối "Cảnh báo IP" trên hồ sơ, chỉ dựng cho Quản trị viên (spec 0036, AC-12 tới AC-15). */
export function KhoiCanhBaoIp({ email }: { email: string }) {
  const { data, error, isError, isRefetching, refetch } = useTuyChonCanhBaoIp();
  const doi = useDoiTuyChonCanhBaoIp();
  // Tự giữ cờ bận: `isPending` bật trễ một nhịp, đủ để trả focus nhầm lúc công tắc sắp bị vô hiệu
  const [dangGui, setDangGui] = useState<DoiTuyChonCanhBaoIp | "kiem-tra" | null>(null);
  const [loi, setLoi] = useState<string | null>(null);
  const [choXacNhan, setChoXacNhan] = useState<DoiTuyChonCanhBaoIp | null>(null);
  const refSapChan = useRef<HTMLButtonElement>(null);
  const refDaChan = useRef<HTMLButtonElement>(null);
  const canTraFocus = useRef<RefObject<HTMLButtonElement | null> | null>(null);
  const daCuon = useRef(false);

  // Khối hiện sau khi tải xong nên trình duyệt không tự cuộn tới neo (AC-10)
  const coDuLieu = data !== undefined;
  useEffect(() => {
    if (!coDuLieu || daCuon.current || window.location.hash !== `#${ID_TIEU_DE_CANH_BAO_IP}`) return;
    daCuon.current = true;
    const tieuDe = document.getElementById(ID_TIEU_DE_CANH_BAO_IP);
    tieuDe?.scrollIntoView();
    tieuDe?.focus();
  }, [coDuLieu]);

  // Công tắc bị vô hiệu lúc lưu làm focus rơi về body; trả lại khi xong (AC-15)
  const ban = dangGui !== null;
  useEffect(() => {
    if (ban || choXacNhan || !canTraFocus.current) return;
    const dich = canTraFocus.current;
    canTraFocus.current = null;
    if (document.activeElement === null || document.activeElement === document.body) {
      dich.current?.focus();
    }
  }, [ban, choXacNhan]);

  function luu(giaTri: DoiTuyChonCanhBaoIp) {
    setDangGui(giaTri);
    doi.mutate(giaTri, {
      onSuccess: () => notifySuccess("Đã lưu tùy chọn cảnh báo"),
      onError: (e) =>
        setLoi(laKhongConQuyen(e) ? KHONG_CON_QUYEN : "Không lưu được tùy chọn cảnh báo. Vui lòng thử lại."),
      onSettled: () => setDangGui(null),
    });
  }

  async function gat(hienTai: TuyChonCanhBaoIp, truong: keyof DoiTuyChonCanhBaoIp, bat: boolean) {
    setLoi(null);
    canTraFocus.current = truong === "nhanSapChan" ? refSapChan : refDaChan;
    const giaTri = { nhanSapChan: hienTai.nhanSapChan, nhanDaChan: hienTai.nhanDaChan, [truong]: bat };
    if (truong !== "nhanSapChan" || bat) {
      luu(giaTri);
      return;
    }
    // Hỏi theo số liệu mới nhất; tải lại hỏng thì cứ gửi, server vẫn đúng (AC-14)
    setDangGui("kiem-tra");
    const moi = await refetch();
    if (!moi.isError && moi.data) {
      giaTri.nhanDaChan = moi.data.nhanDaChan;
      if (moi.data.toiLaNguoiNhanSapChan && moi.data.soNguoiKhacNhanSapChan === 0) {
        setDangGui(null);
        setChoXacNhan(giaTri);
        return;
      }
    }
    luu(giaTri);
  }

  if (laKhongConQuyen(error)) {
    return <p className="type-ui text-muted-foreground">{KHONG_CON_QUYEN}</p>;
  }
  if (!data) {
    if (isError) {
      return (
        <div className="flex flex-col items-start gap-3">
          <p role="alert" className="type-ui text-destructive">
            Không tải được tùy chọn cảnh báo.
          </p>
          <Button variant="outline" loading={isRefetching} onClick={() => void refetch()}>
            <RotateCcw aria-hidden="true" />
            Thử lại
          </Button>
        </div>
      );
    }
    return (
      <div role="status" aria-busy="true" className="flex flex-col gap-4">
        <span className="sr-only">Đang tải tùy chọn cảnh báo</span>
        <Skeleton className="h-14 w-full" />
        <Skeleton className="h-14 w-full" />
      </div>
    );
  }

  const hien = typeof dangGui === "object" && dangGui !== null ? dangGui : data;
  return (
    <div aria-busy={ban} className="flex flex-col gap-5">
      {email.trim() === "" && (
        <p className="type-ui text-muted-foreground">Tài khoản của bạn chưa có email nên sẽ không nhận thư cảnh báo.</p>
      )}
      {loi && (
        <Alert tone="danger" role="alert">
          <CircleAlert aria-hidden="true" />
          <AlertDescription>{loi}</AlertDescription>
        </Alert>
      )}
      <CongTac
        nutRef={refSapChan}
        nhan="Thư khi IP sắp bị chặn"
        moTa="Gửi khi một địa chỉ IP đã thử sai tới 3/4 ngưỡng, để bạn kịp xóa bộ đếm nếu đó là mạng tin cậy."
        soNguoiKhac={data.soNguoiKhacNhanSapChan}
        bat={hien.nhanSapChan}
        voHieu={ban}
        onDoi={(bat) => void gat(data, "nhanSapChan", bat)}
      />
      <CongTac
        nutRef={refDaChan}
        nhan="Thư khi IP đã bị chặn"
        moTa="Gửi khi một địa chỉ IP vừa bị chặn, để bạn kịp gỡ chặn nếu đó là mạng tin cậy."
        soNguoiKhac={data.soNguoiKhacNhanDaChan}
        bat={hien.nhanDaChan}
        voHieu={ban}
        onDoi={(bat) => void gat(data, "nhanDaChan", bat)}
      />

      <AlertDialog
        open={choXacNhan !== null}
        onOpenChange={(open) => {
          if (!open) setChoXacNhan(null);
        }}
      >
        <AlertDialogContent
          onCloseAutoFocus={(event) => {
            event.preventDefault();
            refSapChan.current?.focus();
          }}
        >
          <AlertDialogHeader>
            <AlertDialogTitle>Tắt cảnh báo IP sắp bị chặn?</AlertDialogTitle>
            <AlertDialogDescription>
              Sau khi tắt, không còn Quản trị viên nào nhận cảnh báo IP sắp bị chặn. Bạn vẫn xem được các IP đang đếm
              trên trang IP bị chặn.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel asChild>
              <Button variant="outline">Giữ nhận thư</Button>
            </AlertDialogCancel>
            <AlertDialogAction asChild>
              <Button
                variant="destructive"
                onClick={() => {
                  if (!choXacNhan) return;
                  canTraFocus.current = refSapChan;
                  luu(choXacNhan);
                }}
              >
                Vẫn tắt
              </Button>
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}

type CongTacProps = {
  nutRef: RefObject<HTMLButtonElement | null>;
  nhan: string;
  moTa: string;
  soNguoiKhac: number;
  bat: boolean;
  voHieu: boolean;
  onDoi: (bat: boolean) => void;
};

function CongTac({ nutRef, nhan, moTa, soNguoiKhac, bat, voHieu, onDoi }: CongTacProps) {
  const id = useId();
  const idMoTa = `${id}-mo-ta`;
  const idSo = `${id}-so`;
  return (
    <Field orientation="horizontal">
      <Switch
        ref={nutRef}
        id={id}
        checked={bat}
        disabled={voHieu}
        aria-describedby={`${idMoTa} ${idSo}`}
        onCheckedChange={onDoi}
      />
      <FieldContent>
        <FieldLabel htmlFor={id}>{nhan}</FieldLabel>
        <FieldDescription id={idMoTa}>{moTa}</FieldDescription>
        <FieldDescription id={idSo}>
          {soNguoiKhac > 0 ? `${soNguoiKhac} Quản trị viên khác đang nhận` : "Chưa có Quản trị viên nào khác nhận"}
        </FieldDescription>
      </FieldContent>
    </Field>
  );
}
