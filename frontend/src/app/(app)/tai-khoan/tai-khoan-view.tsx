"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { CircleAlert, Plus } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useRef } from "react";
import { DataTable } from "@/components/data/data-table";
import { parseTableParams } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { khoaCot } from "@/components/data/use-cot-an";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { useHoSo } from "@/lib/auth/use-ho-so";
import { LUA_CHON_TOA_QUERY_KEY, type TaiKhoanTomTat, type ToaNhaTomTat } from "@/lib/tai-khoan";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { BoLocTaiKhoan, chonToa, docBoLoc, doiHienCuDanCu, THAM_SO_LOC } from "./bo-loc-tai-khoan";
import { cotTaiKhoan } from "./cot-tai-khoan";
import { KhungRongTaiKhoan } from "./cu-dan-cu";

/**
 * Danh sách tài khoản (spec 0008, AC-5, AC-17) theo mẫu Bảng danh sách của `design.md`. Ô tìm gửi sau 300 ms ngừng
 * gõ hoặc khi nhấn Enter; mọi bộ lọc và trang nằm trên URL. BQL không có ô lọc vai trò. Ô lọc Tòa lấy danh sách tòa
 * theo vai trò (spec 0043). Admin có thêm ô lọc và cột Tòa phụ trách, dùng chung danh sách tòa (spec 0044).
 */
export function TaiKhoanView() {
  const searchParams = useSearchParams();
  const { page, size } = parseTableParams(searchParams);
  const boLoc = docBoLoc(searchParams);
  const capNhatUrl = useCapNhatUrl(searchParams);
  const oCuDanCuRef = useRef<HTMLButtonElement>(null);
  const hoSo = useHoSo().data;
  const laAdmin = hoSo?.vaiTro.includes("QUAN_TRI_VIEN") ?? false;
  // Chờ biết vai trò rồi mới chọn nguồn tòa: lúc hoSo chưa có, laAdmin là false (spec 0043, AC-4, AC-8)
  const coOLocToa = hoSo !== undefined;
  // BQL lấy tòa trong phạm vi từ GET /buildings (spec 0042); Admin lấy mọi tòa từ endpoint riêng (spec 0043)
  const toaNhaBql = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
    enabled: coOLocToa && !laAdmin,
  });
  const toaNhaAdmin = useQuery<ToaNhaTomTat[], ApiError>({
    queryKey: LUA_CHON_TOA_QUERY_KEY,
    queryFn: () => api<ToaNhaTomTat[]>(client.GET("/api/v1/accounts/building-options")),
    enabled: coOLocToa && laAdmin,
  });
  const nguonToa = laAdmin
    ? { toa: toaNhaAdmin.data ?? [], daTai: toaNhaAdmin.isSuccess }
    : { toa: toaNhaBql.data?.items ?? [], daTai: toaNhaBql.isSuccess };

  const query = useQuery<PageResponse<TaiKhoanTomTat>, ApiError>({
    queryKey: ["tai-khoan", "danh-sach", page, size, boLoc],
    queryFn: () =>
      api<PageResponse<TaiKhoanTomTat>>(
        client.GET("/api/v1/accounts", { params: { query: { page, size, ...boLoc } } }),
      ),
    placeholderData: keepPreviousData,
  });

  // Bật hiện cư dân cũ chỉ làm danh sách rộng ra, nên không tính là đang lọc (spec 0047)
  const dangLoc = THAM_SO_LOC.some((ten) => ten !== "hienCuDanCu" && boLoc[ten]);
  const coTheDangAnCuDanCu =
    hoSo !== undefined && !laAdmin && boLoc.hienCuDanCu !== "true" && boLoc.chuaCoHoSo !== "true";
  function hienCuDanCu() {
    // Nút sẽ biến mất cùng khung rỗng, nên chuyển focus về ô đánh dấu trước (AC-10)
    oCuDanCuRef.current?.focus();
    doiHienCuDanCu(capNhatUrl, true);
  }
  const loiToa = query.error?.errorCode === "NOT_FOUND" && boLoc.maToaNha ? query.error : null;
  const loiBoLoc = query.error?.errorCode === "VALIDATION_FAILED" ? query.error : null;

  return (
    <>
      <PageHeader
        title="Tài khoản"
        description={
          laAdmin
            ? "Tạo, tìm và quản lý tài khoản của nhân viên và cư dân."
            : "Tạo, tìm và quản lý tài khoản của cư dân."
        }
        actions={
          <Button asChild>
            <Link href="/tai-khoan/moi">
              <Plus aria-hidden="true" />
              Tạo tài khoản
            </Link>
          </Button>
        }
      />
      <div className="flex flex-col gap-4">
        <BoLocTaiKhoan
          boLoc={boLoc}
          laAdmin={hoSo === undefined ? undefined : laAdmin}
          nguonToa={nguonToa}
          capNhatUrl={capNhatUrl}
          oCuDanCuRef={oCuDanCuRef}
        />
        {loiToa ? (
          <ErrorState
            title="Không tìm thấy tòa nhà"
            error={query.error}
            actions={
              <Button type="button" variant="outline" onClick={() => chonToa(capNhatUrl, undefined)}>
                Bỏ lọc tòa
              </Button>
            }
          />
        ) : loiBoLoc ? (
          <Alert tone="danger">
            <CircleAlert aria-hidden />
            <AlertTitle>Bộ lọc trên địa chỉ trang không hợp lệ</AlertTitle>
            <AlertDescription>
              <ul className="list-disc pl-5">
                {loiBoLoc.errors.map((loi) => (
                  <li key={`${loi.field}-${loi.message}`}>{loi.message}</li>
                ))}
              </ul>
            </AlertDescription>
          </Alert>
        ) : (
          <DataTable
            caption="Danh sách tài khoản"
            hideCaption
            columns={cotTaiKhoan(laAdmin)}
            khoaChonCot={khoaCot("tai-khoan", hoSo?.maNguoiDung)}
            query={query}
            page={page}
            size={size}
            onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
            onSizeChange={(next) => capNhatUrl({ size: String(next) })}
            // Danh sách chỉ sắp theo mới tạo trước (AC-5), không cột nào bấm sắp xếp được
            onSortChange={() => undefined}
            emptyState={
              <KhungRongTaiKhoan dangLoc={dangLoc} coTheDangAn={coTheDangAnCuDanCu} onHienCuDanCu={hienCuDanCu} />
            }
            getRowId={(row) => row.maNguoiDung}
          />
        )}
      </div>
    </>
  );
}
