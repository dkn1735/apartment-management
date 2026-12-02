"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { RefreshCw, TriangleAlert } from "lucide-react";
import { useMemo, useState } from "react";
import { z } from "zod";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { FormAlert } from "@/components/form/form-alert";
import { notifyInfo, notifySuccess } from "@/components/feedback/notify";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Textarea } from "@/components/ui/textarea";
import type { ApiError } from "@/lib/api/api";
import { formatThangNam } from "@/lib/bieu-phi";
import { chayDoiSoat, lamMoiDoiSoat, xacNhanGiaoDich, type GiaoDichDoiSoat } from "@/lib/doi-soat";
import { EMPTY_VALUE, formatTien } from "@/lib/format";
import { toneKetQuaDoiSoat } from "@/lib/thong-bao-phi";

type XacNhanDialogProps = {
  giaoDich: GiaoDichDoiSoat | null;
  onOpenChange: (open: boolean) => void;
};

/** Hộp thoại xác nhận đối soát và gạch nợ (spec 0027, AC-21). */
export function XacNhanDialog({ giaoDich, onOpenChange }: XacNhanDialogProps) {
  if (!giaoDich) return null;
  return <XacNhanDialogNoiDung key={giaoDich.maGiaoDich} giaoDich={giaoDich} onOpenChange={onOpenChange} />;
}

function XacNhanDialogNoiDung({
  giaoDich,
  onOpenChange,
}: {
  giaoDich: GiaoDichDoiSoat;
  onOpenChange: (open: boolean) => void;
}) {
  const queryClient = useQueryClient();
  const laChenhLech = giaoDich.ketQuaDoiSoat === "Chênh lệch";
  const [ketQuaDaDoi, setKetQuaDaDoi] = useState(false);

  const schema = useMemo(
    () =>
      z.object({
        ghiChu: z
          .string()
          .trim()
          .max(500, "Ghi chú tối đa 500 ký tự.")
          .refine((val) => !laChenhLech || val.length > 0, "Vui lòng nhập ghi chú khi kết quả đối soát bị chênh lệch."),
      }),
    [laChenhLech],
  );

  const form = useApiForm({
    schema,
    defaultValues: { ghiChu: "" },
  });

  const confirmMutation = useMutation({
    mutationFn: (values: z.infer<typeof schema>) =>
      xacNhanGiaoDich(giaoDich.maGiaoDich, {
        ketQuaDaXem: giaoDich.ketQuaDoiSoat === "Chênh lệch" ? "Chênh lệch" : "Khớp",
        ghiChu: values.ghiChu ? values.ghiChu : undefined,
      }),
    onSuccess: () => {
      lamMoiDoiSoat(queryClient);
      notifySuccess(`Đã xác nhận đối soát giao dịch ${giaoDich.maGiaoDich}.`);
      onOpenChange(false);
    },
    onError: (err) => {
      if ((err as ApiError)?.errorCode === "THANHTOAN_KET_QUA_DA_DOI") {
        setKetQuaDaDoi(true);
      }
    },
  });

  const rerunMutation = useMutation({
    mutationFn: () =>
      chayDoiSoat({
        soPhieu: giaoDich.soPhieu ?? undefined,
      }),
    onSuccess: (ketQua) => {
      lamMoiDoiSoat(queryClient);
      notifyInfo(
        `Đã chạy lại đối soát (${ketQua.soGiaoDich} giao dịch: ${ketQua.khop} khớp, ${ketQua.chenhLech} chênh lệch).`,
      );
      onOpenChange(false);
    },
  });

  const formId = `xac-nhan-form-${giaoDich.maGiaoDich}`;

  return (
    <Dialog open onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>Xác nhận đối soát {giaoDich.maGiaoDich}</DialogTitle>
          <DialogDescription>
            Kiểm tra lại số tiền và kết quả đối soát trước khi gạch nợ công nợ thông báo phí.
          </DialogDescription>
        </DialogHeader>

        <KeyValueList
          variant="striped"
          items={[
            {
              label: "Kết quả đối soát",
              value: (
                <StatusBadge tone={toneKetQuaDoiSoat(giaoDich.ketQuaDoiSoat)}>{giaoDich.ketQuaDoiSoat}</StatusBadge>
              ),
            },
            { label: "Căn hộ", value: giaoDich.maCanHo ?? EMPTY_VALUE },
            { label: "Kỳ tính phí", value: giaoDich.kyTinhPhi ? formatThangNam(giaoDich.kyTinhPhi) : EMPTY_VALUE },
            { label: "Số tiền giao dịch", value: formatTien(giaoDich.soTien) },
            {
              label: "Dư nợ hiện tại",
              value: giaoDich.duNoHienTai != null ? formatTien(giaoDich.duNoHienTai) : EMPTY_VALUE,
            },
          ]}
        />

        {ketQuaDaDoi && (
          <Alert tone="warning" role="alert">
            <TriangleAlert aria-hidden="true" />
            <AlertTitle>Kết quả đối soát đã thay đổi</AlertTitle>
            <AlertDescription>
              <p>
                Dư nợ của thông báo phí đã thay đổi so với lúc đối soát trước. Hãy chạy đối soát lại trước khi xác nhận.
              </p>
              <div>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  loading={rerunMutation.isPending}
                  onClick={() => rerunMutation.mutate()}
                >
                  <RefreshCw aria-hidden="true" className="size-4" />
                  Chạy đối soát lại
                </Button>
              </div>
              <FormAlert error={rerunMutation.error as ApiError | null} focusKey={0} />
            </AlertDescription>
          </Alert>
        )}

        <form
          id={formId}
          onSubmit={form.submitWith(async (values) => {
            setKetQuaDaDoi(false);
            await confirmMutation.mutateAsync(values);
          })}
          noValidate
          className="flex flex-col gap-4"
        >
          {!ketQuaDaDoi && <FormAlert error={form.formError} focusKey={form.formErrorKey} />}
          <FormField
            control={form.control}
            name="ghiChu"
            label="Ghi chú đối soát"
            required={laChenhLech}
            description={
              laChenhLech
                ? "Bắt buộc giải trình lý do chênh lệch số tiền (tối đa 500 ký tự)."
                : "Tùy chọn, tối đa 500 ký tự."
            }
            render={(field) => <Textarea {...field} rows={3} maxLength={500} />}
          />
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Hủy
            </Button>
            <SubmitButton form={form}>Xác nhận gạch nợ</SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
