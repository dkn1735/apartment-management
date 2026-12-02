"use client";

import { useMutation } from "@tanstack/react-query";
import { AlertTriangle, Send } from "lucide-react";
import { useMemo, useState } from "react";
import * as z from "zod";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { useApiForm } from "@/components/form/use-api-form";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { FieldGroup } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { formatThangNam } from "@/lib/bieu-phi";
import { formatNgay, formatSo, formatTien, ngayHomNay } from "@/lib/format";
import {
  congNgayIso,
  laNgayIsoHopLe,
  phatHanhThongBaoPhi,
  type KetQuaPhatHanhResponse,
  type KiemTraPhatHanhResponse,
} from "@/lib/thong-bao-phi";

type PhatHanhDialogProps = {
  kyTinhPhi: string;
  maToaNha?: string;
  kiemTra: KiemTraPhatHanhResponse;
  onThanhCong: (ketQua: KetQuaPhatHanhResponse) => void;
};

/**
 * Hộp thoại xác nhận phát hành thông báo phí hàng loạt (spec 0026, AC-20, AC-23).
 */
export function PhatHanhDialog({ kyTinhPhi, maToaNha, kiemTra, onThanhCong }: PhatHanhDialogProps) {
  const [open, setOpen] = useState(false);
  const batBuocHanMoi = kiemTra.soHanDaQua > 0;

  const schema = useMemo(
    () =>
      z.object({
        hanThanhToan: z
          .string()
          .transform((v) => v.trim())
          .superRefine((v, ctx) => {
            if (v.length === 0) {
              if (batBuocHanMoi) {
                ctx.addIssue({ code: "custom", message: "Vui lòng chọn hạn thanh toán mới" });
              }
              return;
            }
            if (!laNgayIsoHopLe(v)) {
              ctx.addIssue({ code: "custom", message: "Hạn thanh toán không hợp lệ" });
              return;
            }
            const homNay = ngayHomNay();
            if (v <= homNay) {
              ctx.addIssue({ code: "custom", message: "Hạn thanh toán phải sau hôm nay" });
              return;
            }
            if (v > congNgayIso(homNay, 90)) {
              ctx.addIssue({ code: "custom", message: "Hạn thanh toán không quá 90 ngày kể từ hôm nay" });
            }
          }),
      }),
    [batBuocHanMoi],
  );

  type Values = z.output<typeof schema>;
  const form = useApiForm({
    schema,
    defaultValues: { hanThanhToan: "" },
  });

  const mutation = useMutation({
    mutationFn: (values: Values) =>
      phatHanhThongBaoPhi({
        kyTinhPhi,
        maToaNha: maToaNha || undefined,
        hanThanhToan: values.hanThanhToan || undefined,
      }),
  });

  const onSubmit = form.submitWith(async (values) => {
    try {
      const ketQua = await mutation.mutateAsync(values);
      setOpen(false);
      onThanhCong(ketQua);
    } catch (error) {
      if (error instanceof ApiError && error.errorCode === "THONGBAOPHI_HAN_DA_QUA" && error.errors.length === 0) {
        form.setError("hanThanhToan", { type: "server", message: messageFor(error) });
        form.setFocus("hanThanhToan");
        return;
      }
      throw error;
    }
  });

  const dangGui = form.formState.isSubmitting || mutation.isPending;
  const kyHienThi = formatThangNam(kyTinhPhi);

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (dangGui) return;
        setOpen(next);
        if (next) {
          form.reset({ hanThanhToan: "" });
        }
      }}
    >
      <DialogTrigger asChild>
        <Button type="button" variant="primary" disabled={kiemTra.soBanNhap === 0}>
          <Send aria-hidden="true" className="size-4" />
          Phát hành {formatSo(kiemTra.soBanNhap)} thông báo kỳ {kyHienThi}
        </Button>
      </DialogTrigger>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>Phát hành thông báo phí kỳ {kyHienThi}</DialogTitle>
          <DialogDescription>
            Sẽ phát hành {formatSo(kiemTra.soBanNhap)} thông báo{maToaNha ? ` tại tòa ${maToaNha}` : ""} với tổng tiền{" "}
            {formatTien(kiemTra.tongTienPhaiThu)}.
          </DialogDescription>
        </DialogHeader>

        <div className="flex flex-col gap-3">
          {kiemTra.soKhongNguoiNhan > 0 && (
            <Alert tone="warning">
              <AlertTriangle aria-hidden="true" />
              <AlertTitle>Căn hộ chưa có người nhận email</AlertTitle>
              <AlertDescription>
                {kiemTra.soKhongNguoiNhan} căn không có cư dân nhận email, các thông báo này sẽ ở trạng thái Gửi thông
                báo thất bại
              </AlertDescription>
            </Alert>
          )}

          {kiemTra.soHanDaQua > 0 && (
            <Alert tone="warning">
              <AlertTriangle aria-hidden="true" />
              <AlertTitle>Cần gia hạn thanh toán</AlertTitle>
              <AlertDescription>
                {kiemTra.soHanDaQua} thông báo đã quá hạn thanh toán, vui lòng chọn hạn mới cho cả lô
                {kiemTra.hanSomNhat ? ` (hạn sớm nhất hiện tại ${formatNgay(kiemTra.hanSomNhat)})` : ""}.
              </AlertDescription>
            </Alert>
          )}
        </div>

        <form
          onSubmit={onSubmit}
          noValidate
          aria-label={`Phát hành thông báo phí kỳ ${kyHienThi}`}
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />

          <FieldGroup>
            <FormField
              control={form.control}
              name="hanThanhToan"
              label="Hạn thanh toán mới"
              required={batBuocHanMoi}
              description={
                batBuocHanMoi
                  ? "Bắt buộc do có bản nháp đã quá hạn (sau hôm nay, tối đa 90 ngày)."
                  : "Để trống nếu giữ nguyên hạn của từng bản nháp."
              }
              render={(field) => <Input type="date" {...field} />}
            />
          </FieldGroup>

          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline" disabled={dangGui}>
                Hủy
              </Button>
            </DialogClose>
            <Button type="submit" variant="primary" loading={dangGui} disabled={dangGui}>
              {dangGui ? "Đang phát hành..." : "Xác nhận phát hành"}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
