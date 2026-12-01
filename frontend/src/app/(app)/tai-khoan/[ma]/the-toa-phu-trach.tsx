"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useMemo, useState } from "react";
import { notifySuccess } from "@/components/feedback/notify";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { FormAlert } from "@/components/form/form-alert";
import { SectionHeader } from "@/components/layout/section-header";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { api, ApiError, client } from "@/lib/api/api";
import { khoaChiTiet, khoaToaPhuTrach, type TaiKhoanToaNha } from "@/lib/tai-khoan";

type TheToaPhuTrachProps = {
  maNguoiDung: string;
};

function cungTap(a: readonly string[], b: readonly string[]): boolean {
  if (a.length !== b.length) return false;
  const setB = new Set(b);
  return a.every((x) => setB.has(x));
}

/**
 * Thẻ "Tòa phụ trách" trên trang chi tiết tài khoản (spec 0022, AC-15, AC-17).
 * Chỉ hiện và chỉ gọi API khi người xem là QUAN_TRI_VIEN (do trang cha quyết định).
 */
export function TheToaPhuTrach({ maNguoiDung }: TheToaPhuTrachProps) {
  const queryClient = useQueryClient();
  const loiId = useId();
  const checkboxPrefix = useId();

  const [daChonDraft, setDaChonDraft] = useState<string[] | null>(null);
  const [loiLuu, setLoiLuu] = useState<ApiError | null>(null);
  const [loiFocusKey, setLoiFocusKey] = useState(0);

  const query = useQuery<TaiKhoanToaNha, ApiError>({
    queryKey: khoaToaPhuTrach(maNguoiDung),
    queryFn: () =>
      api<TaiKhoanToaNha>(
        client.GET("/api/v1/accounts/{maNguoiDung}/buildings", {
          params: { path: { maNguoiDung } },
        }),
      ),
  });

  useEffect(() => {
    if (query.isError && query.error.errorCode === "NOT_FOUND") {
      void queryClient.invalidateQueries({ queryKey: khoaChiTiet(maNguoiDung) });
    }
  }, [maNguoiDung, query.error, query.isError, queryClient]);

  const daLuu = useMemo(() => (query.data?.toaNha ?? []).filter((t) => t.duocGan).map((t) => t.maToaNha), [query.data]);
  const hienTai = daChonDraft ?? daLuu;
  const daThayDoi = !cungTap(hienTai, daLuu);

  const luuMutation = useMutation({
    mutationFn: (maToaNha: string[]) =>
      api<TaiKhoanToaNha>(
        client.PUT("/api/v1/accounts/{maNguoiDung}/buildings", {
          params: { path: { maNguoiDung } },
          body: { maToaNha },
        }),
      ),
    onSuccess: (data) => {
      queryClient.setQueryData(khoaToaPhuTrach(maNguoiDung), data);
      setDaChonDraft(null);
      setLoiLuu(null);
      notifySuccess("Đã cập nhật tòa phụ trách");
    },
    onError: (error) => {
      const apiError = error instanceof ApiError ? error : null;
      if (apiError?.errorCode === "NOT_FOUND") {
        setLoiLuu(apiError);
        setLoiFocusKey((k) => k + 1);
        void queryClient.invalidateQueries({ queryKey: khoaChiTiet(maNguoiDung) });
        return;
      }
      if (apiError) {
        setLoiLuu(apiError);
        setLoiFocusKey((k) => k + 1);
      }
      if (apiError?.errorCode === "AUTH_ROLE_NOT_BUILDING_SCOPED" || apiError?.errorCode === "VALIDATION_FAILED") {
        // Lựa chọn chưa lưu bị bỏ vì dữ liệu trên server đã khác (AC-15)
        setDaChonDraft(null);
        void queryClient.invalidateQueries({ queryKey: khoaToaPhuTrach(maNguoiDung) });
      }
    },
  });

  const doiChon = (maToaNha: string, checked: boolean) => {
    const goc = daChonDraft ?? daLuu;
    const tiep = checked ? [...goc, maToaNha] : goc.filter((x) => x !== maToaNha);
    setDaChonDraft(cungTap(tiep, daLuu) ? null : tiep);
  };

  const handleLuu = () => {
    setLoiLuu(null);
    luuMutation.mutate(hienTai);
  };

  const handleHuy = () => {
    setDaChonDraft(null);
    setLoiLuu(null);
  };

  return (
    <Card className="lg:col-span-2">
      <SectionHeader as="h2" title="Tòa phụ trách" />
      {query.isPending ? (
        <div aria-busy="true" className="mt-4 flex flex-col gap-3">
          <span className="sr-only">Đang tải</span>
          <Skeleton className="h-5 w-48" />
          <Skeleton className="h-5 w-40" />
          <Skeleton className="h-9 w-32" />
        </div>
      ) : query.isError ? (
        <QueryErrorState
          headingLevel="h3"
          title="Không tải được danh sách tòa phụ trách"
          error={query.error}
          onRetry={() => query.refetch()}
          retrying={query.isFetching}
          className="mt-2 py-6"
        />
      ) : !query.data.apDung ? (
        <p className="mt-4 type-body text-muted-foreground">
          Tài khoản này không có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ nên không cần gán tòa.
        </p>
      ) : query.data.toaNha.length === 0 ? (
        <p className="mt-4 type-body text-muted-foreground">Chưa có tòa nhà nào</p>
      ) : (
        <div className="mt-4 flex flex-col gap-4">
          <FormAlert id={loiId} error={loiLuu} focusKey={loiFocusKey} />
          <fieldset aria-describedby={loiLuu ? loiId : undefined} className="flex flex-col gap-3">
            <legend className="sr-only">Tòa phụ trách</legend>
            {query.data.toaNha.map((toa) => {
              const id = `${checkboxPrefix}-${toa.maToaNha}`;
              const checked = hienTai.includes(toa.maToaNha);
              return (
                <div key={toa.maToaNha} className="flex items-start gap-3">
                  <Checkbox
                    id={id}
                    checked={checked}
                    disabled={luuMutation.isPending}
                    onCheckedChange={(state) => doiChon(toa.maToaNha, state === true)}
                  />
                  <Label htmlFor={id} className="cursor-pointer font-normal">
                    {toa.maToaNha} · {toa.tenToaNha}
                  </Label>
                </div>
              );
            })}
          </fieldset>
          <div className="flex flex-wrap gap-2">
            <Button type="button" disabled={!daThayDoi} loading={luuMutation.isPending} onClick={handleLuu}>
              Lưu
            </Button>
            <Button type="button" variant="outline" disabled={!daThayDoi || luuMutation.isPending} onClick={handleHuy}>
              Hủy
            </Button>
          </div>
        </div>
      )}
    </Card>
  );
}
