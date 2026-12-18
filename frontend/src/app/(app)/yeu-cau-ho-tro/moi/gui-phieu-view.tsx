"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { House } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useId, useState } from "react";
import { EmptyState } from "@/components/feedback/empty-state";
import { notifySuccess } from "@/components/feedback/notify";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { SelectControl } from "@/components/form/field-controls";
import { ChonTepDinhKem } from "@/components/form/chon-tep-dinh-kem";
import { FormAlert } from "@/components/form/form-alert";
import { FormField } from "@/components/form/form-field";
import { SubmitButton } from "@/components/form/submit-button";
import { useApiForm } from "@/components/form/use-api-form";
import { useHangDoiTep, type HamTaiTep } from "@/components/form/use-hang-doi-tep";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { FieldGroup } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { SelectItem } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/api";
import {
  CAN_CUA_TOI_QUERY_KEY,
  chiSoTepHong,
  guiPhieuHoTro,
  guiPhieuSchema,
  layCanCuaToi,
  MO_TA_TOI_DA,
  PHAN_LOAI_SU_CO,
  PHIEU_HO_TRO_QUERY_KEY,
  TIEU_DE_TOI_DA,
  VI_TRI_TOI_DA,
  type GiaTriGuiPhieu,
} from "@/lib/phieu-ho-tro";
import { CAU_TEP } from "@/lib/tep-dinh-kem";

export const CAU_KHONG_CU_TRU = "Bạn chưa cư trú tại căn hộ nào nên chưa gửi được phiếu.";

/** Trang gửi phiếu: tải các căn của tôi rồi hiện form (spec 0038, AC-11). */
export function GuiPhieuView({ taiTep }: { taiTep?: HamTaiTep } = {}) {
  const canQuery = useQuery<string[], ApiError>({ queryKey: CAN_CUA_TOI_QUERY_KEY, queryFn: layCanCuaToi });

  return (
    <>
      <PageHeader
        title="Gửi phiếu yêu cầu hỗ trợ"
        description="Báo sự cố hoặc nhờ ban quản lý hỗ trợ cho căn hộ bạn đang cư trú."
      />
      {canQuery.isPending ? (
        <div aria-busy="true" className="flex flex-col gap-4">
          <span className="sr-only">Đang tải</span>
          <Skeleton className="h-10 w-full max-w-2xl" />
          <Skeleton className="h-48 w-full max-w-2xl" />
        </div>
      ) : canQuery.isError ? (
        <Card>
          <QueryErrorState title="Không tải được danh sách căn hộ" error={canQuery.error} onRetry={canQuery.refetch} />
        </Card>
      ) : canQuery.data.length === 0 ? (
        <EmptyState
          icon={House}
          title="Chưa gửi được phiếu"
          description={CAU_KHONG_CU_TRU}
          action={
            <Button asChild variant="outline">
              <Link href="/yeu-cau-ho-tro">Về danh sách phiếu</Link>
            </Button>
          }
        />
      ) : (
        <GuiPhieuForm canHo={canQuery.data} taiTep={taiTep} />
      )}
    </>
  );
}

function GuiPhieuForm({ canHo, taiTep }: { canHo: string[]; taiTep?: HamTaiTep }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [daGui, setDaGui] = useState(false);
  const [loiTep, setLoiTep] = useState<string | null>(null);
  const tepId = useId();
  const hangDoi = useHangDoiTep({ taiLen: taiTep });
  const goiYTrangThaiId = `${tepId}-trang-thai`;
  const cauKhoaNut = hangDoi.dangTai ? CAU_TEP.DANG_TAI : hangDoi.coLoi ? CAU_TEP.CO_LOI : null;

  const form = useApiForm({
    schema: guiPhieuSchema,
    defaultValues: {
      maCanHo: canHo.length === 1 ? canHo[0] : "",
      phanLoaiSuCo: "",
      tieuDe: "",
      moTaChiTiet: "",
      viTri: "",
    },
  });

  const mutation = useMutation({
    mutationFn: (values: GiaTriGuiPhieu) => guiPhieuHoTro(values, hangDoi.maTep),
    onMutate: () => setLoiTep(null),
    onError: (error) => {
      // 422: bỏ đúng các tệp server từ chối, giữ nguyên mọi ô khác và các tệp còn lại
      if (error instanceof ApiError && error.errorCode === "TEP_KHONG_GAN_DUOC") {
        hangDoi.boTheoChiSo(chiSoTepHong(error));
        setLoiTep(CAU_TEP.KHONG_GAN_DUOC);
      }
    },
    onSuccess: async (phieu) => {
      setDaGui(true);
      await queryClient.invalidateQueries({ queryKey: PHIEU_HO_TRO_QUERY_KEY });
      notifySuccess(`Đã gửi phiếu ${phieu.maTicket}.`);
      router.push(`/phieu-ho-tro/${phieu.maTicket}`);
    },
  });

  /** Lỗi gắn tệp đã được `onError` xử lý tại chỗ, nên không để `FormAlert` hiện câu về ảnh (AC-16). */
  async function guiVaXuLyLoiTep(values: GiaTriGuiPhieu) {
    try {
      await mutation.mutateAsync(values);
    } catch (error) {
      if (!(error instanceof ApiError && error.errorCode === "TEP_KHONG_GAN_DUOC")) throw error;
    }
  }

  return (
    <Card className="max-w-2xl">
      <CardContent className="pt-6">
        <form noValidate onSubmit={form.submitWith(guiVaXuLyLoiTep)}>
          <FieldGroup>
            <FormAlert error={form.formError} focusKey={form.formErrorKey} />
            <FormField
              control={form.control}
              name="maCanHo"
              label="Căn hộ"
              required
              render={(field) => (
                <SelectControl field={field} placeholder="Chọn căn hộ">
                  {canHo.map((ma) => (
                    <SelectItem key={ma} value={ma}>
                      {ma}
                    </SelectItem>
                  ))}
                </SelectControl>
              )}
            />
            <FormField
              control={form.control}
              name="phanLoaiSuCo"
              label="Phân loại"
              required
              render={(field) => (
                <SelectControl field={field} placeholder="Chọn phân loại">
                  {PHAN_LOAI_SU_CO.map((loai) => (
                    <SelectItem key={loai} value={loai}>
                      {loai}
                    </SelectItem>
                  ))}
                </SelectControl>
              )}
            />
            <FormField
              control={form.control}
              name="tieuDe"
              label="Tiêu đề"
              required
              description={`Từ 5 đến ${TIEU_DE_TOI_DA} ký tự`}
              render={(field) => <Input {...field} autoComplete="off" />}
            />
            <FormField
              control={form.control}
              name="moTaChiTiet"
              label="Mô tả chi tiết"
              required
              description={`Từ 10 đến ${MO_TA_TOI_DA} ký tự. Nói rõ chuyện gì xảy ra và từ khi nào.`}
              render={(field) => <Textarea {...field} rows={6} />}
            />
            <FormField
              control={form.control}
              name="viTri"
              label="Vị trí"
              description={`Không bắt buộc, tối đa ${VI_TRI_TOI_DA} ký tự. Ví dụ: hành lang tầng 3.`}
              render={(field) => <Input {...field} autoComplete="off" />}
            />
            <ChonTepDinhKem id={tepId} hangDoi={hangDoi} loi={loiTep} />
            <div className="flex flex-col items-end gap-2">
              {cauKhoaNut && (
                <p id={goiYTrangThaiId} className="type-caption text-muted-foreground">
                  {cauKhoaNut}
                </p>
              )}
              <div className="flex flex-wrap justify-end gap-3">
                <Button asChild variant="outline">
                  <Link href="/yeu-cau-ho-tro">Hủy</Link>
                </Button>
                <SubmitButton
                  form={form}
                  disabled={daGui || cauKhoaNut !== null}
                  aria-describedby={cauKhoaNut ? goiYTrangThaiId : undefined}
                >
                  Gửi phiếu
                </SubmitButton>
              </div>
            </div>
          </FieldGroup>
        </form>
      </CardContent>
    </Card>
  );
}
