"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useEffect, useMemo, useState } from "react";
import { useWatch } from "react-hook-form";
import * as z from "zod";
import { StatusBadge } from "@/components/data/status-badge";
import { notifySuccess } from "@/components/feedback/notify";
import { SelectControl } from "@/components/form/field-controls";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { Button } from "@/components/ui/button";
import { Combobox } from "@/components/ui/combobox";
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
import { SelectItem } from "@/components/ui/select";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import type { components } from "@/lib/api/schema";
import { CAN_HO_QUERY_KEY, toneTrangThai, type CanHo } from "@/lib/can-ho";
import {
  chuanHoaSoSeri,
  doDaiCodePoint,
  lamMoiDongHo,
  LOAI_DONG_HO,
  NOI_LAP_LUA_CHON,
  parseChiSo,
  SO_SERI_HOP_LE_REGEX,
  VI_TRI_TOI_DA,
  type DongHo,
  type LoaiDongHo,
  type NoiLap,
} from "@/lib/chi-so";
import { TOA_NHA_QUERY_KEY, type KhuVucDungChung, type ToaNha } from "@/lib/toa-nha";

const TAT_CA_TOA = "TAT_CA";

function taoSchema(coDinhCanHo: boolean) {
  return z
    .object({
      noiLap: z.string(),
      maToaNha: z.string(),
      maCanHo: z.string(),
      maKhuVuc: z.string(),
      loaiDongHo: z.string().min(1, "Vui lòng chọn loại đồng hồ"),
      viTriLapDat: z
        .string()
        .refine((v) => doDaiCodePoint(v) >= 1, "Vui lòng nhập vị trí lắp đặt")
        .refine((v) => doDaiCodePoint(v) <= VI_TRI_TOI_DA, `Vị trí lắp đặt tối đa ${VI_TRI_TOI_DA} ký tự`),
      soSeri: z.string().refine((v) => {
        const chuan = chuanHoaSoSeri(v);
        return chuan.length === 0 || SO_SERI_HOP_LE_REGEX.test(chuan);
      }, "Số seri chỉ gồm chữ, số và các ký tự . / -, tối đa 50 ký tự"),
      chiSoBanDau: z
        .string()
        .refine((v) => v.trim().length > 0, "Vui lòng nhập chỉ số ban đầu")
        .refine(
          (v) => parseChiSo(v) !== undefined,
          "Chỉ số ban đầu phải là số không âm, tối đa 10 chữ số nguyên và 2 chữ số thập phân",
        ),
      ngayLapDat: z.string(),
    })
    .superRefine((values, ctx) => {
      if (coDinhCanHo) return;
      if (values.noiLap === "CAN_HO" && !values.maCanHo.trim()) {
        ctx.addIssue({ code: "custom", path: ["maCanHo"], message: "Vui lòng chọn căn hộ" });
      }
      if (values.noiLap === "KHU_VUC" && !values.maKhuVuc.trim()) {
        ctx.addIssue({ code: "custom", path: ["maKhuVuc"], message: "Vui lòng chọn khu vực chung" });
      }
    });
}

type Values = z.output<ReturnType<typeof taoSchema>>;

function giaTriMacDinh(maCanHo?: string): Values {
  return {
    noiLap: "CAN_HO",
    maToaNha: TAT_CA_TOA,
    maCanHo: maCanHo ?? "",
    maKhuVuc: "",
    loaiDongHo: "",
    viTriLapDat: "",
    soSeri: "",
    chiSoBanDau: "0",
    ngayLapDat: "",
  };
}

type LapDongHoDialogProps = {
  /** Có mặt khi mở từ trang chi tiết căn hộ: khóa sẵn căn hộ (spec 0017, AC-19). */
  maCanHo?: string;
  /** Danh sách tòa nhà sẵn có từ trang cha (nếu đã tải). */
  toaNha?: readonly ToaNha[];
};

/**
 * Hộp thoại lắp đồng hồ mới dùng chung cho `/chi-so` và trang chi tiết căn hộ (spec 0017, AC-7, AC-8, AC-9, AC-19).
 */
export function LapDongHoDialog({ maCanHo, toaNha }: LapDongHoDialogProps) {
  const coDinhCanHo = Boolean(maCanHo);
  const [open, setOpen] = useState(false);
  const [tuKhoaCanHo, setTuKhoaCanHo] = useState("");
  const [tuKhoaCanHoTre, setTuKhoaCanHoTre] = useState("");
  const [canHoChon, setCanHoChon] = useState<CanHo | null>(null);
  const [tuKhoaKhuVuc, setTuKhoaKhuVuc] = useState("");
  const [tuKhoaKhuVucTre, setTuKhoaKhuVucTre] = useState("");
  const [khuVucChon, setKhuVucChon] = useState<KhuVucDungChung | null>(null);

  const queryClient = useQueryClient();
  const schema = useMemo(() => taoSchema(coDinhCanHo), [coDinhCanHo]);
  const form = useApiForm({ schema, defaultValues: giaTriMacDinh(maCanHo) });

  const noiLap = useWatch({ control: form.control, name: "noiLap" }) as NoiLap;
  const maToaNha = useWatch({ control: form.control, name: "maToaNha" });
  const toaLoc = maToaNha && maToaNha !== TAT_CA_TOA ? maToaNha : undefined;

  useEffect(() => {
    const gon = tuKhoaCanHo.trim().slice(0, 20);
    const henGio = setTimeout(() => setTuKhoaCanHoTre(gon), gon ? 200 : 0);
    return () => clearTimeout(henGio);
  }, [tuKhoaCanHo]);

  useEffect(() => {
    const gon = tuKhoaKhuVuc.trim().slice(0, 50);
    const henGio = setTimeout(() => setTuKhoaKhuVucTre(gon), gon ? 200 : 0);
    return () => clearTimeout(henGio);
  }, [tuKhoaKhuVuc]);

  const toaNhaQuery = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
    enabled: open && !coDinhCanHo && !toaNha,
  });

  const canHoQuery = useQuery<PageResponse<CanHo>, ApiError>({
    queryKey: [...CAN_HO_QUERY_KEY, "lua-chon-lap-dong-ho", toaLoc, tuKhoaCanHoTre],
    queryFn: () =>
      api<PageResponse<CanHo>>(
        client.GET("/api/v1/apartments", {
          params: {
            query: {
              maToaNha: toaLoc,
              q: tuKhoaCanHoTre || undefined,
              size: 50,
              sort: "maCanHo,asc",
            },
          },
        }),
      ),
    enabled: open && !coDinhCanHo && noiLap === "CAN_HO",
  });

  const khuVucQuery = useQuery<PageResponse<KhuVucDungChung>, ApiError>({
    queryKey: ["khu-vuc-chung", "lua-chon-lap-dong-ho", toaLoc, tuKhoaKhuVucTre],
    queryFn: () =>
      api<PageResponse<KhuVucDungChung>>(
        client.GET("/api/v1/common-areas", {
          params: {
            query: {
              maToaNha: toaLoc,
              q: tuKhoaKhuVucTre || undefined,
              size: 50,
              sort: "tenKhuVuc,asc",
            },
          },
        }),
      ),
    enabled: open && !coDinhCanHo && noiLap === "KHU_VUC",
  });

  const mutation = useMutation({
    mutationFn: (values: Values) => {
      const soSeriChuan = chuanHoaSoSeri(values.soSeri);
      const chiSoBanDau = parseChiSo(values.chiSoBanDau) ?? 0;
      const ngayLapDat = values.ngayLapDat.trim();
      const body = {
        ...(maCanHo
          ? { maCanHo }
          : values.noiLap === "CAN_HO"
            ? { maCanHo: values.maCanHo.trim() }
            : { maKhuVuc: values.maKhuVuc.trim() }),
        loaiDongHo: values.loaiDongHo as LoaiDongHo,
        viTriLapDat: values.viTriLapDat.normalize("NFC").trim(),
        soSeri: soSeriChuan.length > 0 ? soSeriChuan : null,
        chiSoBanDau,
        ...(ngayLapDat ? { ngayLapDat } : {}),
      };
      return api<DongHo>(
        client.POST("/api/v1/meters", {
          body: body as unknown as components["schemas"]["LapDongHoRequest"],
        }),
      );
    },
  });

  const onSubmit = form.submitWith(async (values) => {
    const ketQua = await mutation.mutateAsync(values);
    lamMoiDongHo(queryClient);
    notifySuccess(`Đã lắp đồng hồ ${ketQua.maDongHo}`);
    setOpen(false);
  });

  const danhSachToaNha = toaNha ?? toaNhaQuery.data?.items ?? [];
  const danhSachCanHo = canHoQuery.data?.items ?? [];
  const luaChonCanHo = danhSachCanHo.map((c) => ({
    value: c.maCanHo,
    label: `${c.maCanHo} (${c.tenToaNha}, tầng ${c.soTang})`,
    content: (
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-col">
          <span className="font-medium text-foreground">{c.maCanHo}</span>
          <span className="type-caption text-muted-foreground">
            {c.tenToaNha} · Tầng {c.soTang}
          </span>
        </div>
        <StatusBadge tone={toneTrangThai(c.trangThaiSuDung)}>{c.trangThaiSuDung}</StatusBadge>
      </div>
    ),
  }));

  const danhSachKhuVuc = khuVucQuery.data?.items ?? [];
  const luaChonKhuVuc = danhSachKhuVuc.map((kv) => ({
    value: kv.maKhuVuc,
    label: `${kv.tenKhuVuc} (${kv.maKhuVuc})`,
    content: (
      <div className="flex flex-col">
        <span className="font-medium text-foreground">{kv.tenKhuVuc}</span>
        <span className="type-caption text-muted-foreground">
          {kv.maKhuVuc} · {kv.tenToaNha}
          {kv.viTri ? ` · ${kv.viTri}` : ""}
        </span>
      </div>
    ),
  }));

  const tieuDe = maCanHo ? `Lắp đồng hồ căn hộ ${maCanHo}` : "Lắp đồng hồ mới";
  const moTa = maCanHo
    ? `Ghi nhận đồng hồ điện hoặc nước mới lắp tại căn hộ ${maCanHo}.`
    : "Chọn nơi lắp (căn hộ hoặc khu vực chung), loại đồng hồ và chỉ số ban đầu.";

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (next) {
          setTuKhoaCanHo("");
          setTuKhoaCanHoTre("");
          setCanHoChon(null);
          setTuKhoaKhuVuc("");
          setTuKhoaKhuVucTre("");
          setKhuVucChon(null);
          form.reset(giaTriMacDinh(maCanHo));
        }
      }}
    >
      <DialogTrigger asChild>
        <Button type="button">
          <Plus aria-hidden="true" />
          Lắp đồng hồ
        </Button>
      </DialogTrigger>
      <DialogContent className="max-h-[90vh] overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{tieuDe}</DialogTitle>
          <DialogDescription>{moTa}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit} noValidate aria-label={tieuDe} className="flex flex-col gap-5">
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />
          <FieldGroup>
            {!coDinhCanHo && (
              <>
                <FormField
                  control={form.control}
                  name="noiLap"
                  label="Loại nơi lắp"
                  required
                  render={(field) => (
                    <SelectControl
                      field={{
                        ...field,
                        onChange: (val: string) => {
                          field.onChange(val);
                          form.setValue("maCanHo", "", { shouldValidate: false });
                          form.setValue("maKhuVuc", "", { shouldValidate: false });
                          form.clearErrors(["maCanHo", "maKhuVuc"]);
                          setCanHoChon(null);
                          setKhuVucChon(null);
                        },
                      }}
                    >
                      {NOI_LAP_LUA_CHON.map((opt) => (
                        <SelectItem key={opt.value} value={opt.value}>
                          {opt.label}
                        </SelectItem>
                      ))}
                    </SelectControl>
                  )}
                />
                <FormField
                  control={form.control}
                  name="maToaNha"
                  label="Lọc theo tòa nhà"
                  description="Tùy chọn, giúp thu hẹp danh sách căn hộ hoặc khu vực chung"
                  render={(field) => (
                    <SelectControl
                      field={{
                        ...field,
                        onChange: (val: string) => {
                          field.onChange(val);
                          form.setValue("maCanHo", "", { shouldValidate: false });
                          form.setValue("maKhuVuc", "", { shouldValidate: false });
                          setCanHoChon(null);
                          setKhuVucChon(null);
                        },
                      }}
                    >
                      <SelectItem value={TAT_CA_TOA}>Tất cả tòa nhà</SelectItem>
                      {danhSachToaNha.map((t) => (
                        <SelectItem key={t.maToaNha} value={t.maToaNha}>
                          {t.tenToaNha}
                        </SelectItem>
                      ))}
                    </SelectControl>
                  )}
                />
                {noiLap === "CAN_HO" ? (
                  <FormField
                    control={form.control}
                    name="maCanHo"
                    label="Căn hộ"
                    description="Tìm theo một phần mã căn hộ"
                    required
                    render={({ name: _name, onChange, value, ...fieldProps }) => (
                      <Combobox
                        {...fieldProps}
                        value={value}
                        onValueChange={(maMoi) => {
                          setCanHoChon(danhSachCanHo.find((c) => c.maCanHo === maMoi) ?? null);
                          onChange(maMoi);
                        }}
                        options={luaChonCanHo}
                        selectedLabel={
                          canHoChon?.maCanHo === value
                            ? `${canHoChon.maCanHo} (${canHoChon.tenToaNha}, tầng ${canHoChon.soTang})`
                            : value || undefined
                        }
                        placeholder="Chọn căn hộ"
                        searchPlaceholder="Nhập mã căn hộ..."
                        searchValue={tuKhoaCanHo}
                        onSearchChange={setTuKhoaCanHo}
                        loading={canHoQuery.isFetching}
                        errorText={canHoQuery.isError ? "Không tải được danh sách căn hộ" : undefined}
                        emptyText="Không tìm thấy căn hộ phù hợp."
                      />
                    )}
                  />
                ) : (
                  <FormField
                    control={form.control}
                    name="maKhuVuc"
                    label="Khu vực chung"
                    description="Tìm theo tên hoặc mã khu vực dùng chung"
                    required
                    render={({ name: _name, onChange, value, ...fieldProps }) => (
                      <Combobox
                        {...fieldProps}
                        value={value}
                        onValueChange={(maMoi) => {
                          setKhuVucChon(danhSachKhuVuc.find((kv) => kv.maKhuVuc === maMoi) ?? null);
                          onChange(maMoi);
                        }}
                        options={luaChonKhuVuc}
                        selectedLabel={
                          khuVucChon?.maKhuVuc === value
                            ? `${khuVucChon.tenKhuVuc} (${khuVucChon.maKhuVuc})`
                            : value || undefined
                        }
                        placeholder="Chọn khu vực chung"
                        searchPlaceholder="Nhập tên hoặc mã khu vực..."
                        searchValue={tuKhoaKhuVuc}
                        onSearchChange={setTuKhoaKhuVuc}
                        loading={khuVucQuery.isFetching}
                        errorText={khuVucQuery.isError ? "Không tải được danh sách khu vực chung" : undefined}
                        emptyText="Không tìm thấy khu vực chung phù hợp."
                      />
                    )}
                  />
                )}
              </>
            )}
            <FormField
              control={form.control}
              name="loaiDongHo"
              label="Loại đồng hồ"
              required
              render={(field) => (
                <SelectControl field={field} placeholder="Chọn loại đồng hồ">
                  {LOAI_DONG_HO.map((loai) => (
                    <SelectItem key={loai} value={loai}>
                      {loai}
                    </SelectItem>
                  ))}
                </SelectControl>
              )}
            />
            <FormField
              control={form.control}
              name="viTriLapDat"
              label="Vị trí lắp đặt"
              description="Ví dụ: Hộp kỹ thuật hành lang tầng 1, tối đa 150 ký tự"
              required
              render={(field) => <Input maxLength={VI_TRI_TOI_DA} {...field} />}
            />
            <FormField
              control={form.control}
              name="soSeri"
              label="Số seri"
              description="Không bắt buộc; hệ thống tự bỏ khoảng trắng và viết hoa"
              render={(field) => <Input maxLength={50} placeholder="Ví dụ: SN-ELEC-001" {...field} />}
            />
            <FormField
              control={form.control}
              name="chiSoBanDau"
              label="Chỉ số ban đầu"
              description="Số không âm, dùng dấu phẩy hoặc dấu chấm cho phần thập phân (tối đa 2 chữ số)"
              required
              render={(field) => <Input inputMode="decimal" {...field} />}
            />
            <FormField
              control={form.control}
              name="ngayLapDat"
              label="Ngày lắp đặt"
              description="Để trống sẽ tự động lấy ngày hôm nay theo hệ thống"
              render={(field) => <Input type="date" {...field} />}
            />
          </FieldGroup>
          <DialogFooter>
            <DialogClose asChild>
              <Button type="button" variant="outline">
                Hủy
              </Button>
            </DialogClose>
            <SubmitButton form={form}>Lắp đồng hồ</SubmitButton>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
