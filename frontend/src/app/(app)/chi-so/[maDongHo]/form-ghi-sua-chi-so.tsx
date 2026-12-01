"use client";

import { TriangleAlert } from "lucide-react";
import { useId, useMemo, useState } from "react";
import { useWatch } from "react-hook-form";
import * as z from "zod";
import { CheckboxControl } from "@/components/form/field-controls";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { useApiForm } from "@/components/form/use-api-form";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { FieldGroup } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/api";
import { messageFor } from "@/lib/api/error-messages";
import { moTaAnhDongHo } from "@/lib/anh-chi-so";
import { notifyInfo } from "@/components/feedback/notify";
import {
  chiSoNhap,
  doDaiCodePoint,
  formatChiSo,
  GHI_CHU_TOI_DA,
  guiGhiChiSo,
  guiSuaChiSo,
  parseChiSoDoc,
  phanLoaiChiSo,
  thongBaoCanhBaoChiSo,
  timBanGhiVuaGui,
  type BanGhiChiSo,
  type DongHo,
} from "@/lib/chi-so";
import { AnhMinhChungBanGhi } from "../anh-minh-chung-ban-ghi";
import { NutLuuChoAnh } from "./nut-luu-cho-anh";
import { CAU_CAN_ANH, OAnhDongHo } from "./o-anh-dong-ho";

type FormGhiSuaChiSoProps = {
  mode: "ghi" | "sua";
  dongHo: DongHo;
  kyHienTai: string;
  chiSoKyTruoc: number;
  mucSoSanh: number | null;
  banGhiHienTai?: BanGhiChiSo | null;
  dangBoQua?: boolean;
  onThanhCong: (banGhi: BanGhiChiSo) => void;
  onTaiLaiThongTin: () => Promise<void>;
  onBoQua?: () => void;
  onBaoSuCo?: () => void;
  onHuySua?: () => void;
};

/**
 * Form ghi mới hoặc sửa chỉ số kỳ hiện tại (spec 0018, AC-15, AC-16, AC-17, AC-19; spec 0019, AC-10, AC-16; spec 0021, AC-13).
 */
export function FormGhiSuaChiSo({
  mode,
  dongHo,
  kyHienTai,
  chiSoKyTruoc,
  mucSoSanh,
  banGhiHienTai,
  dangBoQua = false,
  onThanhCong,
  onTaiLaiThongTin,
  onBoQua,
  onBaoSuCo,
  onHuySua,
}: FormGhiSuaChiSoProps) {
  const canhBaoId = useId();
  const [serverBatThuong, setServerBatThuong] = useState(false);
  const [dangTaiAnh, setDangTaiAnh] = useState(false);
  const laGhiLaiLoi = mode === "sua" && banGhiHienTai?.trangThaiGhi === "Chưa ghi nhận/Đồng hồ lỗi";
  const laDutNiemPhong = mode === "sua" && banGhiHienTai?.loaiSuCo === "Đứt niêm phong";

  const schema = useMemo(
    () =>
      z
        .object({
          chiSoHienTai: z
            .string()
            .refine((v) => v.trim().length > 0, "Vui lòng nhập chỉ số")
            .refine((v) => parseChiSoDoc(v) !== undefined, "Chỉ nhập số, tối đa 2 chữ số thập phân"),
          ghiChu: z.string().refine((v) => doDaiCodePoint(v) <= GHI_CHU_TOI_DA, `Tối đa ${GHI_CHU_TOI_DA} ký tự`),
          xacNhanBatThuong: z.boolean(),
          maTepAnh: z.string().nullable(),
          lyDo: z.string().refine((v) => doDaiCodePoint(v) <= GHI_CHU_TOI_DA, `Tối đa ${GHI_CHU_TOI_DA} ký tự`),
        })
        .superRefine((values, ctx) => {
          if (mode === "sua" && doDaiCodePoint(values.lyDo) < 1) {
            ctx.addIssue({ code: "custom", path: ["lyDo"], message: "Vui lòng nhập lý do sửa" });
          }
          const so = parseChiSoDoc(values.chiSoHienTai);
          if (so === undefined) return;
          // Kết quả chờ xác minh phải có ảnh, kể cả khi sửa mà không đổi gì (spec 0021, AC-5)
          const choXacMinh = laDutNiemPhong || phanLoaiChiSo(so, chiSoKyTruoc, mucSoSanh).loai === "GIAM";
          if (choXacMinh && values.maTepAnh === null) {
            ctx.addIssue({ code: "custom", path: ["maTepAnh"], message: CAU_CAN_ANH });
          }
          const ghiChuChuan = values.ghiChu.normalize("NFC").trim() || null;
          const khongDoi =
            mode === "sua" &&
            !laGhiLaiLoi &&
            banGhiHienTai?.chiSoHienTai !== null &&
            banGhiHienTai?.chiSoHienTai !== undefined &&
            so === banGhiHienTai.chiSoHienTai &&
            ghiChuChuan === (banGhiHienTai.ghiChu ?? null) &&
            values.maTepAnh === banGhiHienTai.maTepAnh;
          if (khongDoi) return;
          if (laDutNiemPhong) {
            if (doDaiCodePoint(values.ghiChu) < 1) {
              ctx.addIssue({ code: "custom", path: ["ghiChu"], message: "Vui lòng ghi chú lý do bất thường" });
            }
            return;
          }
          const ketQua = phanLoaiChiSo(so, chiSoKyTruoc, mucSoSanh);
          if (ketQua.batThuong || serverBatThuong) {
            if (doDaiCodePoint(values.ghiChu) < 1) {
              ctx.addIssue({ code: "custom", path: ["ghiChu"], message: "Vui lòng ghi chú lý do bất thường" });
            }
            if (!values.xacNhanBatThuong) {
              ctx.addIssue({
                code: "custom",
                path: ["xacNhanBatThuong"],
                message: "Vui lòng đánh dấu xác nhận đã kiểm tra lại số này",
              });
            }
          }
        }),
    [mode, banGhiHienTai, chiSoKyTruoc, mucSoSanh, serverBatThuong, laGhiLaiLoi, laDutNiemPhong],
  );

  const form = useApiForm({
    schema,
    defaultValues: {
      chiSoHienTai:
        mode === "sua" && banGhiHienTai?.chiSoHienTai !== null && banGhiHienTai?.chiSoHienTai !== undefined
          ? chiSoNhap(banGhiHienTai.chiSoHienTai)
          : "",
      ghiChu: mode === "sua" ? (banGhiHienTai?.ghiChu ?? "") : "",
      xacNhanBatThuong: false,
      maTepAnh: mode === "sua" ? (banGhiHienTai?.maTepAnh ?? null) : null,
      lyDo: "",
    },
  });

  const chiSoRaw = useWatch({ control: form.control, name: "chiSoHienTai" });
  const ghiChuRaw = useWatch({ control: form.control, name: "ghiChu" });
  const maTepAnh = useWatch({ control: form.control, name: "maTepAnh" });
  const soHopLe = parseChiSoDoc(chiSoRaw);
  const ghiChuChuan = ghiChuRaw.normalize("NFC").trim() || null;
  const khongDoiKhiSua =
    mode === "sua" &&
    !laGhiLaiLoi &&
    soHopLe !== undefined &&
    banGhiHienTai?.chiSoHienTai !== null &&
    banGhiHienTai?.chiSoHienTai !== undefined &&
    soHopLe === banGhiHienTai.chiSoHienTai &&
    ghiChuChuan === (banGhiHienTai.ghiChu ?? null) &&
    maTepAnh === banGhiHienTai.maTepAnh;

  const ketQuaTam = soHopLe !== undefined ? phanLoaiChiSo(soHopLe, chiSoKyTruoc, mucSoSanh) : null;
  const loiCanhBao =
    !laDutNiemPhong && ketQuaTam && !khongDoiKhiSua ? thongBaoCanhBaoChiSo(ketQuaTam, chiSoKyTruoc, mucSoSanh) : null;
  const canXacNhan = !laDutNiemPhong && (Boolean(loiCanhBao) || (serverBatThuong && !khongDoiKhiSua));
  const batBuocAnh = laDutNiemPhong || ketQuaTam?.loai === "GIAM";
  const coLoiMang =
    form.formError !== null && (form.formError.errorCode === "BACKEND_UNAVAILABLE" || form.formError.status >= 500);

  const onSubmit = form.submitWith(async (values) => {
    const so = parseChiSoDoc(values.chiSoHienTai);
    if (so === undefined) return;
    const ghiChu = values.ghiChu.normalize("NFC").trim() || null;

    const anh = values.maTepAnh ? { maTepAnh: values.maTepAnh } : {};

    try {
      const ketQua =
        mode === "ghi"
          ? await guiGhiChiSo({
              maDongHo: dongHo.maDongHo,
              kyGhiChiSo: kyHienTai,
              chiSoHienTai: so,
              ...(ghiChu ? { ghiChu } : {}),
              xacNhanBatThuong: canXacNhan ? values.xacNhanBatThuong : false,
              ...anh,
            })
          : await guiSuaChiSo(banGhiHienTai!.maBanGhi, {
              chiSoHienTai: so,
              ...(ghiChu ? { ghiChu } : {}),
              lyDo: values.lyDo.normalize("NFC").trim(),
              xacNhanBatThuong: canXacNhan ? values.xacNhanBatThuong : false,
              ...anh,
            });
      onThanhCong(ketQua);
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.errorCode === "CHISO_CHI_SO_GIAM" || error.errorCode === "CHISO_TANG_BAT_THUONG") {
          setServerBatThuong(true);
          await onTaiLaiThongTin();
          throw error;
        }
        if (error.errorCode === "TEP_KHONG_GAN_DUOC") {
          form.setValue("maTepAnh", null);
          form.setError("maTepAnh", { type: "server", message: messageFor(error) });
          form.setFocus("maTepAnh");
          return;
        }
        if (mode === "ghi" && error.errorCode === "CHISO_DA_GHI_KY_NAY") {
          const daLuu = await timBanGhiVuaGui(dongHo.maDongHo, {
            chiSoHienTai: so,
            ghiChu,
            maTepAnh: values.maTepAnh,
            loaiSuCo: null,
          });
          if (daLuu) {
            onThanhCong(daLuu);
            return;
          }
        }
        if (error.errorCode === "CHISO_SAI_KY" || error.errorCode === "CHISO_DA_GHI_KY_NAY") {
          notifyInfo(messageFor(error));
          await onTaiLaiThongTin();
          return;
        }
      }
      throw error;
    }
  });

  const tieuDe =
    mode === "ghi" ? "Ghi chỉ số mới" : laGhiLaiLoi ? "Ghi lại chỉ số kỳ hiện tại" : "Sửa chỉ số kỳ hiện tại";

  return (
    <Card className="max-w-2xl">
      <CardHeader>
        <h2 className="type-card-title">{tieuDe}</h2>
      </CardHeader>
      <CardContent>
        <form
          onSubmit={(event) => {
            if (dangTaiAnh) event.preventDefault();
            else void onSubmit(event);
          }}
          noValidate
          aria-label={tieuDe}
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FieldGroup>
            <FormField
              control={form.control}
              name="chiSoHienTai"
              label="Chỉ số hiện tại"
              required
              description={
                laDutNiemPhong
                  ? "Bản ghi đứt niêm phong luôn chờ BQL xác minh"
                  : ketQuaTam && !ketQuaTam.batThuong
                    ? `Lượng tiêu thụ dự kiến: ${formatChiSo(ketQuaTam.luongTieuThu)}`
                    : "Nhập số đọc trên đồng hồ, tối đa 2 chữ số thập phân (ví dụ: 1234,5)"
              }
              render={(field) => {
                const describedBy = [field["aria-describedby"], loiCanhBao ? canhBaoId : null]
                  .filter(Boolean)
                  .join(" ");
                return (
                  <Input
                    {...field}
                    inputMode="decimal"
                    autoComplete="off"
                    aria-describedby={describedBy || undefined}
                  />
                );
              }}
            />

            {loiCanhBao && (
              <Alert id={canhBaoId} tone="warning">
                <TriangleAlert aria-hidden="true" />
                <AlertTitle>Cảnh báo chỉ số bất thường</AlertTitle>
                <AlertDescription>{loiCanhBao}</AlertDescription>
              </Alert>
            )}

            <OAnhDongHo
              control={form.control}
              name="maTepAnh"
              batBuoc={batBuocAnh}
              onDangTai={setDangTaiAnh}
              anhDaCo={
                mode === "sua" && banGhiHienTai?.maTepAnh
                  ? {
                      maTep: banGhiHienTai.maTepAnh,
                      xemTruoc: (
                        <AnhMinhChungBanGhi
                          maBanGhi={banGhiHienTai.maBanGhi}
                          maTepAnh={banGhiHienTai.maTepAnh}
                          moTa={moTaAnhDongHo(banGhiHienTai.maDongHo, banGhiHienTai.kyGhiChiSo)}
                        />
                      ),
                    }
                  : undefined
              }
            />

            <FormField
              control={form.control}
              name="ghiChu"
              label="Ghi chú"
              required={canXacNhan || laDutNiemPhong}
              description={
                canXacNhan || laDutNiemPhong
                  ? `Bắt buộc khi chỉ số bất thường hoặc đứt niêm phong, tối đa ${GHI_CHU_TOI_DA} ký tự`
                  : `Tùy chọn, tối đa ${GHI_CHU_TOI_DA} ký tự`
              }
              render={(field) => <Textarea rows={3} maxLength={GHI_CHU_TOI_DA} {...field} />}
            />

            {canXacNhan && (
              <FormField
                control={form.control}
                name="xacNhanBatThuong"
                label="Tôi đã kiểm tra lại số này"
                layout="horizontal"
                required
                render={(field) => <CheckboxControl field={field} />}
              />
            )}

            {mode === "sua" && (
              <FormField
                control={form.control}
                name="lyDo"
                label="Lý do chỉnh sửa"
                required
                description={`Bắt buộc để lưu dấu vết kiểm toán, tối đa ${GHI_CHU_TOI_DA} ký tự`}
                render={(field) => <Textarea rows={3} maxLength={GHI_CHU_TOI_DA} {...field} />}
              />
            )}
          </FieldGroup>

          <div className="flex flex-wrap items-center gap-3">
            <NutLuuChoAnh form={form} dangTaiAnh={dangTaiAnh}>
              {coLoiMang ? "Thử lại" : mode === "ghi" ? "Lưu chỉ số" : "Lưu chỉnh sửa"}
            </NutLuuChoAnh>
            {mode === "ghi" && onBaoSuCo && (
              <Button type="button" variant="outline" size="lg" onClick={onBaoSuCo}>
                Báo sự cố
              </Button>
            )}
            {mode === "ghi" && onBoQua && (
              <Button type="button" variant="outline" size="lg" loading={dangBoQua} onClick={onBoQua}>
                Bỏ qua
              </Button>
            )}
            {mode === "sua" && onHuySua && (
              <Button type="button" variant="outline" size="lg" onClick={onHuySua}>
                Hủy sửa
              </Button>
            )}
          </div>
        </form>
      </CardContent>
    </Card>
  );
}
