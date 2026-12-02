"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Trash2 } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useMemo, useRef } from "react";
import { useFieldArray, useWatch } from "react-hook-form";
import * as z from "zod";
import { notifySuccess } from "@/components/feedback/notify";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SelectControl } from "@/components/form/field-controls";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { SelectItem } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import {
  banHanhBieuPhi,
  BIEU_PHI_QUERY_KEY,
  congThang,
  danhMucBieuPhiQueryKey,
  formatThangNam,
  hauToDonVi,
  laKhoanBacGia,
  laKhoanHopLe,
  layDanhMucBieuPhi,
  NHAN_KHOAN,
  phienBanMoiNhatCuaKhoan,
  THU_TU_KHOAN,
  type BanHanhBieuPhiRequest,
  type DanhMucBieuPhiResponse,
  type KhoanBieuPhi,
} from "@/lib/bieu-phi";
import { formatSo } from "@/lib/format";

const THANG_REGEX = /^[0-9]{4}-(0[1-9]|1[0-2])$/;
const SO_NGUYEN_REGEX = /^[0-9]+$/;

function parseSoNguyen(raw: string): number | null {
  const s = raw.trim();
  if (!SO_NGUYEN_REGEX.test(s)) return null;
  const n = Number(s);
  return Number.isSafeInteger(n) ? n : null;
}

function taoSchema(thangHienTai: string, thangToiDa: string) {
  return z
    .object({
      khoan: z.enum(["PHI_QUAN_LY", "GUI_XE_O_TO", "GUI_XE_MAY", "GUI_XE_MAY_DIEN", "GUI_XE_DAP", "DIEN", "NUOC"]),
      thangHieuLuc: z
        .string()
        .transform((v) => v.normalize("NFC").trim())
        .refine((v) => v.length > 0, "Vui lòng chọn tháng bắt đầu hiệu lực")
        .refine((v) => THANG_REGEX.test(v), "Tháng hiệu lực không hợp lệ")
        .refine((v) => v >= thangHienTai, `Tháng hiệu lực phải từ tháng ${formatThangNam(thangHienTai)} trở đi`)
        .refine((v) => v <= thangToiDa, "Chỉ ban hành trước tối đa 24 tháng"),
      donGia: z.string(),
      bacGia: z.array(
        z.object({
          denMuc: z.string(),
          donGia: z.string(),
        }),
      ),
      canCu: z
        .string()
        .transform((v) => v.normalize("NFC").trim())
        .refine((v) => [...v].length <= 500, "Căn cứ tối đa 500 ký tự"),
    })
    .superRefine((data, ctx) => {
      if (!laKhoanBacGia(data.khoan)) {
        const raw = data.donGia.trim();
        if (!raw) {
          ctx.addIssue({ code: "custom", path: ["donGia"], message: "Vui lòng nhập đơn giá" });
          return;
        }
        const gia = parseSoNguyen(raw);
        if (gia == null) {
          ctx.addIssue({ code: "custom", path: ["donGia"], message: "Đơn giá phải là số nguyên đồng" });
        } else if (gia < 0 || gia > 10_000_000) {
          ctx.addIssue({ code: "custom", path: ["donGia"], message: "Đơn giá từ 0 đến 10.000.000 đồng" });
        }
        return;
      }

      if (data.bacGia.length === 0) {
        ctx.addIssue({ code: "custom", path: ["bacGia"], message: "Vui lòng nhập ít nhất một bậc giá" });
        return;
      }
      if (data.bacGia.length > 10) {
        ctx.addIssue({ code: "custom", path: ["bacGia"], message: "Tối đa 10 bậc giá" });
        return;
      }

      let nguongTruoc: number | null = null;
      data.bacGia.forEach((bac, idx) => {
        const laBacCuoi = idx === data.bacGia.length - 1;
        if (!laBacCuoi) {
          const rawNguong = bac.denMuc.trim();
          if (!rawNguong) {
            ctx.addIssue({
              code: "custom",
              path: ["bacGia", idx, "denMuc"],
              message: "Vui lòng nhập ngưỡng trên của bậc",
            });
            nguongTruoc = null;
          } else {
            const nguong = parseSoNguyen(rawNguong);
            if (nguong == null || nguong < 1 || nguong > 100_000) {
              ctx.addIssue({
                code: "custom",
                path: ["bacGia", idx, "denMuc"],
                message: "Ngưỡng phải là số nguyên từ 1 đến 100.000",
              });
              nguongTruoc = null;
            } else {
              if (nguongTruoc != null && nguong <= nguongTruoc) {
                ctx.addIssue({
                  code: "custom",
                  path: ["bacGia", idx, "denMuc"],
                  message: "Ngưỡng phải lớn hơn ngưỡng của bậc trước",
                });
              }
              nguongTruoc = nguong;
            }
          }
        }

        const rawGia = bac.donGia.trim();
        if (!rawGia) {
          ctx.addIssue({
            code: "custom",
            path: ["bacGia", idx, "donGia"],
            message: "Vui lòng nhập đơn giá",
          });
        } else {
          const gia = parseSoNguyen(rawGia);
          if (gia == null) {
            ctx.addIssue({
              code: "custom",
              path: ["bacGia", idx, "donGia"],
              message: "Đơn giá phải là số nguyên đồng",
            });
          } else if (gia < 0 || gia > 10_000_000) {
            ctx.addIssue({
              code: "custom",
              path: ["bacGia", idx, "donGia"],
              message: "Đơn giá từ 0 đến 10.000.000 đồng",
            });
          }
        }
      });
    });
}

function giaTriDienSanChoKhoan(danhMuc: DanhMucBieuPhiResponse, khoan: KhoanBieuPhi) {
  const khoanInfo = danhMuc.khoan.find((k) => k.khoan === khoan);
  const moiNhat = phienBanMoiNhatCuaKhoan(khoanInfo);
  if (laKhoanBacGia(khoan)) {
    const bac =
      moiNhat && moiNhat.bacGia.length > 0
        ? moiNhat.bacGia.map((b) => ({
            denMuc: b.denMuc == null ? "" : String(b.denMuc),
            donGia: String(b.donGia),
          }))
        : [{ denMuc: "", donGia: "" }];
    return { donGia: "", bacGia: bac };
  }
  return {
    donGia: moiNhat?.donGia != null ? String(moiNhat.donGia) : "",
    bacGia: [{ denMuc: "", donGia: "" }],
  };
}

function BanHanhForm({ danhMuc, khoanMacDinh }: { danhMuc: DanhMucBieuPhiResponse; khoanMacDinh: KhoanBieuPhi }) {
  const router = useRouter();
  const queryClient = useQueryClient();

  const thangHienTai = danhMuc.thangHienTai;
  const thangToiDa = congThang(thangHienTai, 24);
  const thangMacDinh = congThang(thangHienTai, 1);

  const schema = useMemo(() => taoSchema(thangHienTai, thangToiDa), [thangHienTai, thangToiDa]);
  const dienSanBanDau = useMemo(() => giaTriDienSanChoKhoan(danhMuc, khoanMacDinh), [danhMuc, khoanMacDinh]);

  const form = useApiForm({
    schema,
    defaultValues: {
      khoan: khoanMacDinh,
      thangHieuLuc: thangMacDinh,
      donGia: dienSanBanDau.donGia,
      bacGia: dienSanBanDau.bacGia,
      canCu: "",
    },
  });

  const { fields, append, remove, replace } = useFieldArray({
    control: form.control,
    name: "bacGia",
  });

  const khoanDangChon = useWatch({ control: form.control, name: "khoan" });
  const bacGiaDangNhap = useWatch({ control: form.control, name: "bacGia" });
  const khoanTruocDo = useRef<KhoanBieuPhi>(khoanMacDinh);

  useEffect(() => {
    if (khoanDangChon === khoanTruocDo.current) return;
    khoanTruocDo.current = khoanDangChon;
    const dienSan = giaTriDienSanChoKhoan(danhMuc, khoanDangChon);
    form.setValue("donGia", dienSan.donGia, { shouldValidate: false });
    replace(dienSan.bacGia);
    form.clearErrors();
  }, [khoanDangChon, danhMuc, form, replace]);

  const mutation = useMutation({
    mutationFn: (body: BanHanhBieuPhiRequest) => banHanhBieuPhi(body),
  });

  const laBacGia = laKhoanBacGia(khoanDangChon);

  return (
    <Card>
      <CardHeader>
        <h2 className="type-card-title">Thông tin phiên bản biểu phí mới</h2>
      </CardHeader>
      <CardContent>
        <form
          onSubmit={form.submitWith(async (values) => {
            const payload: BanHanhBieuPhiRequest = laKhoanBacGia(values.khoan)
              ? {
                  khoan: values.khoan,
                  thangHieuLuc: values.thangHieuLuc,
                  bacGia: values.bacGia.map((bac, idx) => ({
                    denMuc: idx === values.bacGia.length - 1 ? null : Number(bac.denMuc.trim()),
                    donGia: Number(bac.donGia.trim()),
                  })),
                  canCu: values.canCu || null,
                }
              : {
                  khoan: values.khoan,
                  thangHieuLuc: values.thangHieuLuc,
                  donGia: Number(values.donGia.trim()),
                  canCu: values.canCu || null,
                };

            await mutation.mutateAsync(payload);
            await queryClient.invalidateQueries({ queryKey: BIEU_PHI_QUERY_KEY });
            notifySuccess("Đã ban hành biểu phí dịch vụ");
            router.push("/bieu-phi");
          })}
          noValidate
          className="flex flex-col gap-5"
        >
          <FormAlert error={form.formError} focusKey={form.formErrorKey} />

          <div className="grid gap-4 sm:grid-cols-2">
            <FormField
              control={form.control}
              name="khoan"
              label="Khoản phí"
              required
              render={(field) => (
                <SelectControl field={field}>
                  {THU_TU_KHOAN.map((ma) => (
                    <SelectItem key={ma} value={ma}>
                      {NHAN_KHOAN[ma]}
                    </SelectItem>
                  ))}
                </SelectControl>
              )}
            />

            <FormField
              control={form.control}
              name="thangHieuLuc"
              label="Tháng bắt đầu hiệu lực"
              required
              description={`Từ tháng ${formatThangNam(thangHienTai)} đến ${formatThangNam(thangToiDa)}.`}
              render={(field) => <Input type="month" min={thangHienTai} max={thangToiDa} {...field} />}
            />
          </div>

          {!laBacGia ? (
            <FormField
              control={form.control}
              name="donGia"
              label={`Đơn giá (${hauToDonVi(khoanDangChon)})`}
              required
              description="Số nguyên đồng, từ 0 đến 10.000.000."
              render={(field) => <Input type="text" inputMode="numeric" placeholder="Ví dụ: 8000" {...field} />}
            />
          ) : (
            <div className="flex flex-col gap-3 rounded-md border bg-muted p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="type-card-title text-foreground">Bảng bậc giá ({hauToDonVi(khoanDangChon)})</h3>
                  <p className="type-caption text-muted-foreground">
                    Tối thiểu 1 bậc, tối đa 10 bậc. Bậc cuối tự động áp dụng cho phần tiêu thụ trở lên.
                  </p>
                </div>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={fields.length >= 10}
                  onClick={() => append({ denMuc: "", donGia: "" })}
                >
                  <Plus className="size-4" aria-hidden="true" />
                  Thêm bậc
                </Button>
              </div>

              <div className="flex flex-col gap-3">
                {fields.map((item, idx) => {
                  const laBacCuoi = idx === fields.length - 1;
                  const tuMuc =
                    idx === 0
                      ? "0"
                      : (() => {
                          const nguongTruoc = parseSoNguyen(bacGiaDangNhap?.[idx - 1]?.denMuc ?? "");
                          return nguongTruoc != null ? formatSo(nguongTruoc) : "—";
                        })();

                  return (
                    <div
                      key={item.id}
                      className="grid items-start gap-3 rounded-md border bg-card p-3 sm:grid-cols-[auto_1fr_1fr_auto]"
                    >
                      <div className="flex flex-col gap-1 sm:min-w-24">
                        <span className="type-ui font-medium text-foreground">Bậc {idx + 1}</span>
                        <span className="type-caption text-muted-foreground">Trên mức: {tuMuc}</span>
                      </div>

                      {laBacCuoi ? (
                        <div className="flex flex-col gap-1.5">
                          <span className="type-ui font-medium text-foreground">Ngưỡng trên</span>
                          <p className="flex h-10 items-center rounded-md border bg-muted px-3 type-ui text-muted-foreground">
                            Trở lên
                          </p>
                        </div>
                      ) : (
                        <FormField
                          control={form.control}
                          name={`bacGia.${idx}.denMuc`}
                          label={`Ngưỡng trên bậc ${idx + 1}`}
                          required
                          render={(field) => (
                            <Input type="text" inputMode="numeric" placeholder="Ví dụ: 50" {...field} />
                          )}
                        />
                      )}

                      <FormField
                        control={form.control}
                        name={`bacGia.${idx}.donGia`}
                        label={`Đơn giá bậc ${idx + 1} (${hauToDonVi(khoanDangChon)})`}
                        required
                        render={(field) => (
                          <Input type="text" inputMode="numeric" placeholder="Ví dụ: 1900" {...field} />
                        )}
                      />

                      <div className="flex items-end sm:pt-7">
                        {fields.length > 1 && (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            aria-label={`Xóa bậc ${idx + 1}`}
                            onClick={() => remove(idx)}
                          >
                            <Trash2 className="size-4" aria-hidden="true" />
                          </Button>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          <FormField
            control={form.control}
            name="canCu"
            label="Căn cứ ban hành"
            description="Không bắt buộc, tối đa 500 ký tự."
            render={(field) => (
              <Textarea
                rows={2}
                maxLength={500}
                placeholder="Ví dụ: Quyết định số 12/QĐ-BQL ngày 01/12/2026"
                {...field}
              />
            )}
          />

          <div className="flex flex-wrap items-center gap-3 pt-2">
            <SubmitButton form={form}>Ban hành biểu phí</SubmitButton>
            <Button variant="outline" asChild>
              <Link href="/bieu-phi">Hủy bỏ</Link>
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

/** Trang ban hành biểu phí dịch vụ mới cho Kế toán (spec 0023, AC-15). */
export function BanHanhBieuPhiView() {
  const searchParams = useSearchParams();
  const khoanUrl = searchParams.get("khoan")?.normalize("NFC").trim().toUpperCase();
  const khoanMacDinh: KhoanBieuPhi = laKhoanHopLe(khoanUrl) ? khoanUrl : "PHI_QUAN_LY";

  const danhMucQuery = useQuery({
    queryKey: danhMucBieuPhiQueryKey(),
    queryFn: layDanhMucBieuPhi,
  });

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Ban hành biểu phí"
        description="Ban hành phiên bản giá mới cho một khoản phí, áp dụng từ ngày 1 của tháng được chọn."
        actions={
          <Button variant="outline" asChild>
            <Link href="/bieu-phi">Quay lại danh mục</Link>
          </Button>
        }
      />

      {danhMucQuery.isPending ? (
        <Card role="status">
          <CardContent className="flex flex-col gap-4 pt-6">
            <span className="sr-only">Đang tải</span>
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-24 w-full" />
          </CardContent>
        </Card>
      ) : danhMucQuery.isError ? (
        <QueryErrorState
          title="Không tải được thông tin biểu phí hiện tại"
          error={danhMucQuery.error}
          onRetry={() => danhMucQuery.refetch()}
          retrying={danhMucQuery.isRefetching}
        />
      ) : (
        <BanHanhForm danhMuc={danhMucQuery.data} khoanMacDinh={khoanMacDinh} />
      )}
    </div>
  );
}
