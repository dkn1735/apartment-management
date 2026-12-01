"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Info, ShieldCheck } from "lucide-react";
import { useMemo, useState } from "react";
import { Controller, useWatch } from "react-hook-form";
import * as z from "zod";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { TableActionButton } from "@/components/data/table-action-button";
import { notifyInfo, notifySuccess } from "@/components/feedback/notify";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { Alert, AlertDescription } from "@/components/ui/alert";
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
import { Textarea } from "@/components/ui/textarea";
import { moTaAnhDongHo } from "@/lib/anh-chi-so";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import {
  doDaiCodePoint,
  formatChiSo,
  formatKyHienTai,
  GHI_CHU_TOI_DA,
  guiXacMinhNgoaiLe,
  lamMoiDongHo,
  LOAI_NGOAI_LE,
  luongNgoaiLe,
  parseChiSoDoc,
  parseGiaTriQuayVong,
  type BanGhiChiSo,
  type DongHo,
  type KetQuaXacMinhApi,
  type LoaiNgoaiLe,
} from "@/lib/chi-so";
import { EMPTY_VALUE, formatNgayGio } from "@/lib/format";
import { AnhMinhChungBanGhi } from "./anh-minh-chung-ban-ghi";
import { NhomKetQuaXacMinh, NhomLoaiNgoaiLe } from "./xac-minh-lua-chon";

const MA_LOI_DAU_HOP_THOAI = new Set(["CHISO_CON_BAN_GHI_CU_HON", "CHISO_VUOT_CHI_SO_CUOI", "CHISO_TINH_LAI_AM"]);

type XacMinhDialogProps = {
  banGhi: BanGhiChiSo;
  dongHo: DongHo;
  triggerSize?: "sm" | "lg";
  triggerVariant?: "button" | "icon";
  onThanhCong?: (banGhi: BanGhiChiSo) => void | Promise<void>;
  onTaiLai?: () => void | Promise<void>;
};

/**
 * Hộp thoại BQL xác minh bản ghi ngoại lệ, dùng chung trên `/chi-so/xac-minh` và `/chi-so/[maDongHo]` (spec 0019, AC-15, AC-18; spec 0021, AC-14).
 */
export function XacMinhDialog({
  banGhi,
  dongHo,
  triggerSize = "sm",
  triggerVariant = "button",
  onThanhCong,
  onTaiLai,
}: XacMinhDialogProps) {
  const [open, setOpen] = useState(false);
  const queryClient = useQueryClient();
  const thieuChiSo = banGhi.chiSoHienTai === null;

  const schema = useMemo(
    () =>
      z
        .object({
          ketQua: z.enum(["DUYET", "TU_CHOI"]),
          loaiNgoaiLe: z.string(),
          giaTriQuayVong: z.string(),
          chiSoCuoiCu: z.string(),
          chiSoDauMoi: z.string(),
          luongTieuThu: z.string(),
          ghiChuXacMinh: z
            .string()
            .refine((v) => doDaiCodePoint(v) >= 1, "Vui lòng nhập ghi chú xác minh")
            .refine((v) => doDaiCodePoint(v) <= GHI_CHU_TOI_DA, `Tối đa ${GHI_CHU_TOI_DA} ký tự`),
        })
        .superRefine((values, ctx) => {
          if (values.ketQua !== "DUYET") return;
          if (!LOAI_NGOAI_LE.includes(values.loaiNgoaiLe as LoaiNgoaiLe)) {
            ctx.addIssue({ code: "custom", path: ["loaiNgoaiLe"], message: "Vui lòng chọn loại ngoại lệ" });
            return;
          }
          if (values.loaiNgoaiLe === "Quay vòng số") {
            if (values.giaTriQuayVong.trim().length === 0) {
              ctx.addIssue({ code: "custom", path: ["giaTriQuayVong"], message: "Vui lòng nhập giá trị" });
            } else if (parseGiaTriQuayVong(values.giaTriQuayVong) === undefined) {
              ctx.addIssue({
                code: "custom",
                path: ["giaTriQuayVong"],
                message: "Giá trị quay vòng phải lớn hơn 0, tối đa 10000000000 và tối đa 2 chữ số thập phân",
              });
            }
          } else if (values.loaiNgoaiLe === "Thay đồng hồ") {
            for (const [truong, val] of [
              ["chiSoCuoiCu", values.chiSoCuoiCu],
              ["chiSoDauMoi", values.chiSoDauMoi],
            ] as const) {
              if (val.trim().length === 0) {
                ctx.addIssue({ code: "custom", path: [truong], message: "Vui lòng nhập giá trị" });
              } else if (parseChiSoDoc(val) === undefined) {
                ctx.addIssue({ code: "custom", path: [truong], message: "Chỉ nhập số, tối đa 2 chữ số thập phân" });
              }
            }
          } else if (values.loaiNgoaiLe === "Điều chỉnh") {
            if (values.luongTieuThu.trim().length === 0) {
              ctx.addIssue({ code: "custom", path: ["luongTieuThu"], message: "Vui lòng nhập giá trị" });
            } else if (parseChiSoDoc(values.luongTieuThu) === undefined) {
              ctx.addIssue({
                code: "custom",
                path: ["luongTieuThu"],
                message: "Lượng tiêu thụ phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân",
              });
            }
          }
        }),
    [],
  );

  type Values = z.output<typeof schema>;
  const giaTriMacDinh: Values = {
    ketQua: thieuChiSo ? "TU_CHOI" : "DUYET",
    loaiNgoaiLe: "",
    giaTriQuayVong: "",
    chiSoCuoiCu: "",
    chiSoDauMoi: "",
    luongTieuThu: "",
    ghiChuXacMinh: "",
  };

  const form = useApiForm({ schema, defaultValues: giaTriMacDinh });
  const ketQuaChon = useWatch({ control: form.control, name: "ketQua" });
  const loaiChon = useWatch({ control: form.control, name: "loaiNgoaiLe" });
  const quayVongRaw = useWatch({ control: form.control, name: "giaTriQuayVong" });
  const cuoiCuRaw = useWatch({ control: form.control, name: "chiSoCuoiCu" });
  const dauMoiRaw = useWatch({ control: form.control, name: "chiSoDauMoi" });
  const luongRaw = useWatch({ control: form.control, name: "luongTieuThu" });

  const xemTruoc = useMemo(() => {
    if (ketQuaChon !== "DUYET" || thieuChiSo || !LOAI_NGOAI_LE.includes(loaiChon as LoaiNgoaiLe)) return null;
    return luongNgoaiLe(loaiChon as LoaiNgoaiLe, banGhi.chiSoKyTruoc, banGhi.chiSoHienTai!, {
      giaTriQuayVong: parseGiaTriQuayVong(quayVongRaw),
      chiSoCuoiCu: parseChiSoDoc(cuoiCuRaw),
      chiSoDauMoi: parseChiSoDoc(dauMoiRaw),
      luongTieuThu: parseChiSoDoc(luongRaw),
    });
  }, [
    ketQuaChon,
    thieuChiSo,
    loaiChon,
    banGhi.chiSoKyTruoc,
    banGhi.chiSoHienTai,
    quayVongRaw,
    cuoiCuRaw,
    dauMoiRaw,
    luongRaw,
  ]);

  const mutation = useMutation({
    mutationFn: (values: Values) => {
      const loai = values.ketQua === "DUYET" ? (values.loaiNgoaiLe as LoaiNgoaiLe) : undefined;
      return guiXacMinhNgoaiLe(banGhi.maBanGhi, {
        ketQua: values.ketQua,
        loaiNgoaiLe: loai,
        giaTriQuayVong: loai === "Quay vòng số" ? parseGiaTriQuayVong(values.giaTriQuayVong) : undefined,
        chiSoCuoiCu: loai === "Thay đồng hồ" ? parseChiSoDoc(values.chiSoCuoiCu) : undefined,
        chiSoDauMoi: loai === "Thay đồng hồ" ? parseChiSoDoc(values.chiSoDauMoi) : undefined,
        luongTieuThu: loai === "Điều chỉnh" ? parseChiSoDoc(values.luongTieuThu) : undefined,
        ghiChuXacMinh: values.ghiChuXacMinh.normalize("NFC").trim(),
      });
    },
  });

  const onSubmit = form.submitWith(async (values) => {
    try {
      const ketQua = await mutation.mutateAsync(values);
      lamMoiDongHo(queryClient);
      notifySuccess(ketQua.trangThaiGhi === "Đã ghi nhận" ? "Đã duyệt ngoại lệ" : "Đã từ chối bản ghi");
      setOpen(false);
      await onThanhCong?.(ketQua);
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.errorCode === "CHISO_KHONG_CHO_XAC_MINH") {
          notifyInfo(messageFor(error));
          lamMoiDongHo(queryClient);
          setOpen(false);
          await onTaiLai?.();
          return;
        }
        if (MA_LOI_DAU_HOP_THOAI.has(error.errorCode) && error.errors.length === 0 && error.message) {
          throw new ApiError({
            status: error.status,
            errorCode: error.errorCode,
            message: error.message,
            errors: [{ field: "", message: error.message }],
            requestId: error.requestId,
          });
        }
      }
      throw error;
    }
  });

  const noiLap = dongHo.maCanHo ? `Căn hộ ${dongHo.maCanHo}` : (dongHo.tenKhuVuc ?? dongHo.maKhuVuc ?? EMPTY_VALUE);
  const kyText = formatKyHienTai(banGhi.kyGhiChiSo) ?? banGhi.kyGhiChiSo;

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (next) form.reset(giaTriMacDinh);
      }}
    >
      <DialogTrigger asChild>
        {triggerVariant === "icon" ? (
          <TableActionButton
            icon={ShieldCheck}
            tone="success"
            tooltip="Xác minh chỉ số"
            ariaLabel={`Xác minh chỉ số đồng hồ ${dongHo.maDongHo}`}
          />
        ) : (
          <Button type="button" size={triggerSize} variant="primary">
            Xác minh
          </Button>
        )}
      </DialogTrigger>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>Xác minh bản ghi {banGhi.maBanGhi}</DialogTitle>
          <DialogDescription>
            Đồng hồ {dongHo.maDongHo} ({dongHo.loaiDongHo}) · {noiLap} · Kỳ {kyText}
          </DialogDescription>
        </DialogHeader>

        <div className="rounded-md border p-3">
          <KeyValueList
            variant="divided"
            items={[
              {
                label: "Đồng hồ",
                value: (
                  <span className="inline-flex flex-wrap items-center gap-2">
                    <span>{dongHo.maDongHo}</span>
                    {dongHo.trangThaiDongHo === "Ngừng sử dụng" && <StatusBadge tone="neutral">Đã ngừng</StatusBadge>}
                  </span>
                ),
              },
              { label: "Chỉ số kỳ trước", value: formatChiSo(banGhi.chiSoKyTruoc) },
              { label: "Chỉ số hiện tại", value: formatChiSo(banGhi.chiSoHienTai) },
              ...(banGhi.loaiSuCo ? [{ label: "Loại sự cố", value: banGhi.loaiSuCo }] : []),
              ...(banGhi.ghiChu
                ? [{ label: "Ghi chú kỹ thuật", value: <span className="whitespace-pre-line">{banGhi.ghiChu}</span> }]
                : []),
              { label: "Người ghi", value: `${banGhi.hoTenNguoiGhi} · ${formatNgayGio(banGhi.thoiGianGhi)}` },
            ]}
          />
        </div>

        {banGhi.maTepAnh && (
          <AnhMinhChungBanGhi
            maBanGhi={banGhi.maBanGhi}
            maTepAnh={banGhi.maTepAnh}
            moTa={moTaAnhDongHo(banGhi.maDongHo, banGhi.kyGhiChiSo)}
          />
        )}

        <form
          onSubmit={onSubmit}
          noValidate
          aria-label={`Xác minh bản ghi ${banGhi.maBanGhi}`}
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />

          <FieldGroup>
            <Controller
              control={form.control}
              name="ketQua"
              render={({ field, fieldState }) => (
                <NhomKetQuaXacMinh
                  giaTri={field.value as KetQuaXacMinhApi}
                  thieuChiSo={thieuChiSo}
                  loi={fieldState.error?.message}
                  onChange={(val) => {
                    field.onChange(val);
                    if (val === "TU_CHOI") {
                      form.setValue("loaiNgoaiLe", "");
                      form.clearErrors(["loaiNgoaiLe", "giaTriQuayVong", "chiSoCuoiCu", "chiSoDauMoi", "luongTieuThu"]);
                    }
                  }}
                  onBlur={field.onBlur}
                />
              )}
            />

            {ketQuaChon === "DUYET" && !thieuChiSo && (
              <Controller
                control={form.control}
                name="loaiNgoaiLe"
                render={({ field, fieldState }) => (
                  <NhomLoaiNgoaiLe
                    giaTri={field.value}
                    chiSoKyTruoc={banGhi.chiSoKyTruoc}
                    chiSoHienTai={banGhi.chiSoHienTai!}
                    loi={fieldState.error?.message}
                    onChange={(val) => {
                      field.onChange(val);
                      form.clearErrors(["giaTriQuayVong", "chiSoCuoiCu", "chiSoDauMoi", "luongTieuThu"]);
                    }}
                    onBlur={field.onBlur}
                  />
                )}
              />
            )}

            {ketQuaChon === "DUYET" && loaiChon === "Quay vòng số" && (
              <FormField
                control={form.control}
                name="giaTriQuayVong"
                label="Giá trị quay vòng"
                required
                description="Mốc tối đa trước khi đồng hồ quay về 0 (ví dụ: 10000)"
                render={(field) => <Input inputMode="decimal" autoComplete="off" {...field} />}
              />
            )}

            {ketQuaChon === "DUYET" && loaiChon === "Thay đồng hồ" && (
              <>
                <Alert tone="info">
                  <Info aria-hidden="true" />
                  <AlertDescription>
                    Nếu thiết bị đã đổi mà chưa cập nhật danh mục, hãy dùng chức năng Sửa đồng hồ để cập nhật số seri
                    mới.
                  </AlertDescription>
                </Alert>
                <FormField
                  control={form.control}
                  name="chiSoCuoiCu"
                  label="Chỉ số cuối đồng hồ cũ"
                  required
                  description={`Không nhỏ hơn chỉ số kỳ trước (${formatChiSo(banGhi.chiSoKyTruoc)})`}
                  render={(field) => <Input inputMode="decimal" autoComplete="off" {...field} />}
                />
                <FormField
                  control={form.control}
                  name="chiSoDauMoi"
                  label="Chỉ số đầu đồng hồ mới"
                  required
                  description={`Không lớn hơn chỉ số hiện tại (${formatChiSo(banGhi.chiSoHienTai)})`}
                  render={(field) => <Input inputMode="decimal" autoComplete="off" {...field} />}
                />
              </>
            )}

            {ketQuaChon === "DUYET" && loaiChon === "Điều chỉnh" && (
              <FormField
                control={form.control}
                name="luongTieuThu"
                label="Lượng tiêu thụ điều chỉnh"
                required
                description="Nhập lượng tiêu thụ chốt từ 0 đến 9999999999,99"
                render={(field) => <Input inputMode="decimal" autoComplete="off" {...field} />}
              />
            )}

            {xemTruoc && (
              <div aria-live="polite" className="rounded-md border bg-muted px-3.5 py-2.5 type-ui">
                {xemTruoc.luong !== null ? (
                  <p className="font-medium text-foreground">Lượng tiêu thụ dự kiến: {formatChiSo(xemTruoc.luong)}</p>
                ) : xemTruoc.loi.length > 0 ? (
                  <p className="text-destructive">{xemTruoc.loi[0].message}</p>
                ) : (
                  <p className="text-muted-foreground">Nhập đủ thông số để xem trước lượng tiêu thụ.</p>
                )}
              </div>
            )}

            <FormField
              control={form.control}
              name="ghiChuXacMinh"
              label="Ghi chú xác minh"
              required
              description={`Bắt buộc, tối đa ${GHI_CHU_TOI_DA} ký tự`}
              render={(field) => <Textarea rows={3} maxLength={GHI_CHU_TOI_DA} {...field} />}
            />
          </FieldGroup>

          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                Hủy
              </Button>
            </DialogClose>
            <SubmitButton form={form}>{ketQuaChon === "DUYET" ? "Xác nhận duyệt" : "Xác nhận từ chối"}</SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
