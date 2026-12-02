"use client";

import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, CheckCircle2, ReceiptText } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useId, useState } from "react";
import { DataTable } from "@/components/data/data-table";
import { parseTableParams } from "@/components/data/table-params";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { EmptyState } from "@/components/feedback/empty-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Card, CardContent } from "@/components/ui/card";
import { FieldError } from "@/components/ui/field";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { formatThangNam } from "@/lib/bieu-phi";
import {
  danhSachThongBaoPhiQueryKey,
  kiemTraPhatHanh,
  kiemTraPhatHanhQueryKey,
  kiemTraTinhPhi,
  kiemTraTinhPhiQueryKey,
  KY_TINH_PHI_REGEX,
  kyHienTaiTrinhDuyet,
  kyMacDinh,
  lamMoiThongBaoPhi,
  layDanhSachThongBaoPhi,
  type KetQuaGuiLaiResponse,
  type KetQuaPhatHanhResponse,
  type KetQuaTinhPhiResponse,
  type KiemTraPhatHanhResponse,
  type KiemTraTinhPhiResponse,
  type ThongBaoPhiTomTat,
} from "@/lib/thong-bao-phi";
import { TOA_NHA_QUERY_KEY, type ToaNha } from "@/lib/toa-nha";
import { COT_TINH_PHI } from "./bang-tinh-phi-columns";
import { KhoiKiemTraDuLieu } from "./khoi-kiem-tra-du-lieu";
import { KhoiPhatHanh } from "./khoi-phat-hanh";
import { KhoiTienDoGui } from "./khoi-tien-do-gui";
import { TinhPhiDialog } from "./tinh-phi-dialog";

const TAT_CA = "TAT_CA";

/**
 * Màn hình tính thông báo phí kỳ và xem danh sách bản nháp (spec 0024 AC-22, spec 0025 AC-16).
 */
export function TinhPhiKyView() {
  const searchParams = useSearchParams();
  const capNhatUrl = useCapNhatUrl(searchParams);
  const queryClient = useQueryClient();
  const { page, size } = parseTableParams(searchParams);

  const kyUrl = searchParams.get("ky")?.trim() ?? "";
  const toaUrl = searchParams.get("toa")?.trim() || undefined;
  const kyGoiY = kyMacDinh();
  const kyHieuLuc = KY_TINH_PHI_REGEX.test(kyUrl) ? kyUrl : kyGoiY;

  const [kyInput, setKyInput] = useState(kyUrl || kyGoiY);
  const [loiKyInput, setLoiKyInput] = useState<string | undefined>(() =>
    kyUrl && !KY_TINH_PHI_REGEX.test(kyUrl) ? "Nhập kỳ dạng YYYY-MM, ví dụ 2026-11" : undefined,
  );
  const [tomTatTinhPhi, setTomTatTinhPhi] = useState<KetQuaTinhPhiResponse | null>(null);
  const [ketQuaPhatHanh, setKetQuaPhatHanh] = useState<KetQuaPhatHanhResponse | null>(null);
  const [ketQuaGuiLai, setKetQuaGuiLai] = useState<KetQuaGuiLaiResponse | null>(null);

  const kyInputId = useId();
  const kyMoTaId = `${kyInputId}-mo-ta`;
  const kyLoiId = `${kyInputId}-loi`;
  const toaSelectId = `${kyInputId}-toa`;

  const hopLeDeGoi = !loiKyInput && KY_TINH_PHI_REGEX.test(kyHieuLuc);

  const toaNhaQuery = useQuery<PageResponse<ToaNha>, ApiError>({
    queryKey: [...TOA_NHA_QUERY_KEY, "lua-chon"],
    queryFn: () =>
      api<PageResponse<ToaNha>>(
        client.GET("/api/v1/buildings", { params: { query: { size: 100, sort: "tenToaNha,asc" } } }),
      ),
  });

  const checkQuery = useQuery<KiemTraTinhPhiResponse, ApiError>({
    queryKey: kiemTraTinhPhiQueryKey(kyHieuLuc),
    queryFn: () => kiemTraTinhPhi(kyHieuLuc),
    enabled: hopLeDeGoi,
  });

  const publishCheckQuery = useQuery<KiemTraPhatHanhResponse, ApiError>({
    queryKey: kiemTraPhatHanhQueryKey(kyHieuLuc, toaUrl),
    queryFn: () => kiemTraPhatHanh(kyHieuLuc, toaUrl),
    enabled: hopLeDeGoi,
    refetchInterval: (q) => ((q.state.data?.soDangGui ?? 0) > 0 ? 5000 : false),
  });

  const listQuery = useQuery<PageResponse<ThongBaoPhiTomTat>, ApiError>({
    queryKey: danhSachThongBaoPhiQueryKey({ kyTinhPhi: kyHieuLuc, maToaNha: toaUrl, page, size }),
    queryFn: () => layDanhSachThongBaoPhi({ kyTinhPhi: kyHieuLuc, maToaNha: toaUrl, page, size }),
    enabled: hopLeDeGoi,
    placeholderData: keepPreviousData,
  });

  function xuLyDoiKy(giaTriMoi: string) {
    setKyInput(giaTriMoi);
    const cat = giaTriMoi.trim();
    if (!KY_TINH_PHI_REGEX.test(cat)) {
      setLoiKyInput("Nhập kỳ dạng YYYY-MM, ví dụ 2026-11");
      return;
    }
    setLoiKyInput(undefined);
    setTomTatTinhPhi(null);
    setKetQuaPhatHanh(null);
    setKetQuaGuiLai(null);
    capNhatUrl({ ky: cat, page: undefined }, { themLichSu: true });
  }

  function xuLyDoiToa(giaTri: string) {
    setTomTatTinhPhi(null);
    setKetQuaPhatHanh(null);
    setKetQuaGuiLai(null);
    capNhatUrl({ toa: giaTri === TAT_CA ? undefined : giaTri, page: undefined }, { themLichSu: true });
  }

  function xuLyTinhPhiThanhCong(ketQua: KetQuaTinhPhiResponse) {
    setTomTatTinhPhi(ketQua);
    setKetQuaPhatHanh(null);
    setKetQuaGuiLai(null);
    lamMoiThongBaoPhi(queryClient);
  }

  function xuLyPhatHanhThanhCong(ketQua: KetQuaPhatHanhResponse) {
    setKetQuaPhatHanh(ketQua);
    setTomTatTinhPhi(null);
    setKetQuaGuiLai(null);
    lamMoiThongBaoPhi(queryClient);
  }

  function xuLyGuiLaiThanhCong(ketQua: KetQuaGuiLaiResponse) {
    setKetQuaGuiLai(ketQua);
    setTomTatTinhPhi(null);
    setKetQuaPhatHanh(null);
    lamMoiThongBaoPhi(queryClient);
  }

  const kyChuaKetThuc = kyHieuLuc >= kyHienTaiTrinhDuyet();
  const thieuGia = (checkQuery.data?.khoanThieuGia.length ?? 0) > 0;
  const nutTinhPhiBiTat =
    Boolean(loiKyInput) || kyChuaKetThuc || checkQuery.isPending || checkQuery.isError || thieuGia;

  const kyHienThi = formatThangNam(kyHieuLuc);

  return (
    <>
      <div className="mb-4">
        <Link
          href="/thong-bao-phi"
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Quay lại thông báo phí
        </Link>
      </div>

      <PageHeader
        title="Tính phí kỳ"
        description={
          kyHienThi !== "—"
            ? `Kiểm tra dữ liệu, chạy tính phí bản nháp và xem danh sách thông báo của kỳ ${kyHienThi}.`
            : "Kiểm tra dữ liệu, chạy tính phí bản nháp và xem danh sách thông báo theo kỳ."
        }
        actions={
          <TinhPhiDialog
            key={`${kyHieuLuc}-${toaUrl ?? ""}`}
            kyTinhPhi={kyHieuLuc}
            disabled={nutTinhPhiBiTat}
            onThanhCong={xuLyTinhPhiThanhCong}
          />
        }
      />

      <div className="flex flex-col gap-6">
        <Card>
          <CardContent className="pt-6">
            <div className="grid max-w-2xl gap-4 sm:grid-cols-2">
              <div className="flex flex-col gap-2">
                <Label htmlFor={kyInputId}>Kỳ tính phí</Label>
                <Input
                  id={kyInputId}
                  type="month"
                  value={kyInput}
                  placeholder="YYYY-MM"
                  aria-describedby={loiKyInput ? `${kyMoTaId} ${kyLoiId}` : kyMoTaId}
                  aria-invalid={loiKyInput ? true : undefined}
                  onChange={(e) => xuLyDoiKy(e.target.value)}
                />
                <p id={kyMoTaId} className="type-caption text-muted-foreground">
                  Dạng YYYY-MM
                </p>
                <FieldError id={kyLoiId}>{loiKyInput}</FieldError>
              </div>

              <div className="flex flex-col gap-2">
                <Label htmlFor={toaSelectId}>Tòa nhà</Label>
                <Select value={toaUrl ?? TAT_CA} onValueChange={xuLyDoiToa}>
                  <SelectTrigger id={toaSelectId}>
                    <SelectValue placeholder="Tất cả tòa" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value={TAT_CA}>Tất cả tòa</SelectItem>
                    {toaNhaQuery.data?.items.map((toa) => (
                      <SelectItem key={toa.maToaNha} value={toa.maToaNha}>
                        {toa.tenToaNha} ({toa.maToaNha})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
          </CardContent>
        </Card>

        <div aria-live="polite" aria-atomic="true">
          {tomTatTinhPhi && (
            <Alert tone="success">
              <CheckCircle2 aria-hidden="true" />
              <AlertTitle>Tính thông báo phí thành công</AlertTitle>
              <AlertDescription>
                Đã tạo {tomTatTinhPhi.soTao}, cập nhật {tomTatTinhPhi.soCapNhat}, xóa {tomTatTinhPhi.soXoa} thông báo;
                bỏ qua {tomTatTinhPhi.soBoQua} căn
              </AlertDescription>
            </Alert>
          )}

          {ketQuaPhatHanh && (
            <Alert tone={ketQuaPhatHanh.soPhatHanh > 0 ? "success" : "info"}>
              <CheckCircle2 aria-hidden="true" />
              <AlertTitle>Phát hành thông báo phí</AlertTitle>
              <AlertDescription>
                {ketQuaPhatHanh.soPhatHanh === 0
                  ? "Không có bản nháp nào để phát hành"
                  : `Đã phát hành ${ketQuaPhatHanh.soPhatHanh} thông báo, đang gửi ${ketQuaPhatHanh.soThuChoGui} email; ${ketQuaPhatHanh.soKhongNguoiNhan} căn không có người nhận`}
              </AlertDescription>
            </Alert>
          )}

          {ketQuaGuiLai && (
            <Alert tone={ketQuaGuiLai.soGuiLai > 0 ? "success" : "info"}>
              <CheckCircle2 aria-hidden="true" />
              <AlertTitle>Gửi lại thông báo phí</AlertTitle>
              <AlertDescription>
                {ketQuaGuiLai.soGuiLai === 0
                  ? "Không có thông báo thất bại nào đủ điều kiện gửi lại"
                  : `Đã đưa ${ketQuaGuiLai.soGuiLai} thông báo vào hàng đợi gửi lại, đang gửi ${ketQuaGuiLai.soThuChoGui} email; ${ketQuaGuiLai.soKhongNguoiNhan} căn không có người nhận`}
              </AlertDescription>
            </Alert>
          )}
        </div>

        {(hopLeDeGoi || checkQuery.data) && <KhoiKiemTraDuLieu kyTinhPhi={kyHieuLuc} query={checkQuery} />}

        {(hopLeDeGoi || publishCheckQuery.data) && (
          <>
            <KhoiPhatHanh
              kyTinhPhi={kyHieuLuc}
              maToaNha={toaUrl}
              query={publishCheckQuery}
              onPhatHanhThanhCong={xuLyPhatHanhThanhCong}
            />
            <KhoiTienDoGui
              kyTinhPhi={kyHieuLuc}
              maToaNha={toaUrl}
              query={publishCheckQuery}
              onGuiLaiThanhCong={xuLyGuiLaiThanhCong}
            />
          </>
        )}

        {(hopLeDeGoi || listQuery.data) && (
          <section aria-label={`Danh sách thông báo phí kỳ ${kyHienThi}`}>
            <DataTable
              caption="Danh sách thông báo phí của kỳ"
              hideCaption
              columns={COT_TINH_PHI}
              query={listQuery}
              page={page}
              size={size}
              onPageChange={(next) => capNhatUrl({ page: next === 1 ? undefined : String(next) })}
              onSizeChange={(next) => capNhatUrl({ size: next === 20 ? undefined : String(next), page: undefined })}
              onSortChange={() => {}}
              getRowId={(row) => row.maThongBaoPhi}
              emptyState={
                <EmptyState
                  icon={ReceiptText}
                  title="Kỳ này chưa có thông báo phí"
                  description="Kiểm tra dữ liệu phía trên và bấm Tính phí kỳ để lập bản nháp cho các căn hộ."
                />
              }
            />
          </section>
        )}
      </div>
    </>
  );
}
