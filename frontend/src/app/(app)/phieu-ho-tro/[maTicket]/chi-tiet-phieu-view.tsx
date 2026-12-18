"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { useParams } from "next/navigation";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import type { ApiError } from "@/lib/api/api";
import { useHoSo } from "@/lib/auth/use-ho-so";
import { formatNgayGio } from "@/lib/format";
import { chiTietPhieuQueryKey, layChiTietPhieu, toneTrangThaiPhieu, type ChiTietPhieuHoTro } from "@/lib/phieu-ho-tro";
import { DongThoiGian } from "./dong-thoi-gian";
import { TepDinhKemPhieuMuc } from "./tep-dinh-kem-phieu";

const CHUA_PHAN_CONG = "Chưa phân công";
const CHUA_CO_HAN_SLA = "Chưa có hạn SLA";
const CHUA_CO_KET_QUA = "Chưa có kết quả";

function ghiChuTrong(value: string | null | undefined, cauTrong: string) {
  return value ? value : <span className="font-normal text-muted-foreground">{cauTrong}</span>;
}

function thongTinPhieu(phieu: ChiTietPhieuHoTro) {
  return [
    { label: "Mã phiếu", value: phieu.maTicket },
    {
      label: "Trạng thái",
      value: <StatusBadge tone={toneTrangThaiPhieu(phieu.trangThai)}>{phieu.trangThai}</StatusBadge>,
    },
    { label: "Phân loại", value: phieu.phanLoaiSuCo },
    { label: "Căn hộ", value: phieu.maCanHo },
    { label: "Tòa nhà", value: phieu.maToaNha },
    { label: "Vị trí", value: ghiChuTrong(phieu.viTri, "Không ghi vị trí") },
    { label: "Người gửi", value: ghiChuTrong(phieu.nguoiGui, "Không có thông tin") },
    { label: "Thời gian gửi", value: formatNgayGio(phieu.thoiGianGui) },
    { label: "Mức ưu tiên", value: phieu.mucDoUuTien },
    { label: "Kỹ thuật viên", value: ghiChuTrong(phieu.kyThuatVien, CHUA_PHAN_CONG) },
    {
      label: "Hạn hoàn thành (SLA)",
      value: phieu.hanHoanThanhSla ? formatNgayGio(phieu.hanHoanThanhSla) : ghiChuTrong(null, CHUA_CO_HAN_SLA),
    },
    {
      label: "Thời gian hoàn thành",
      value: phieu.thoiGianHoanThanh ? formatNgayGio(phieu.thoiGianHoanThanh) : ghiChuTrong(null, CHUA_CO_KET_QUA),
    },
    { label: "Kết quả theo SLA", value: ghiChuTrong(phieu.ketQuaTuanThuSla, CHUA_CO_KET_QUA) },
    { label: "Lý do từ chối hoặc tạm hoãn", value: ghiChuTrong(phieu.lyDoTuChoiHoacTamHoan, CHUA_CO_KET_QUA) },
    { label: "Kết quả nghiệm thu", value: ghiChuTrong(phieu.ketQuaNghiemThu, CHUA_CO_KET_QUA) },
  ];
}

/** Trang chi tiết phiếu hỗ trợ (spec 0038, AC-12): thông tin, mô tả và dòng thời gian. */
export function ChiTietPhieuView() {
  const params = useParams<{ maTicket: string }>();
  const maTicket = decodeURIComponent(params.maTicket ?? "");
  const laCuDan = useHoSo().data?.vaiTro?.includes("CU_DAN") ?? false;

  const query = useQuery<ChiTietPhieuHoTro, ApiError>({
    queryKey: chiTietPhieuQueryKey(maTicket),
    queryFn: () => layChiTietPhieu(maTicket),
    enabled: maTicket.length > 0,
  });

  if (query.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải chi tiết phiếu</span>
        <Skeleton className="h-10 w-72" />
        <Skeleton className="h-64 w-full" />
        <Skeleton className="h-32 w-full" />
      </div>
    );
  }

  if (query.isError) {
    // Không phân biệt phiếu không tồn tại với phiếu ngoài phạm vi (spec 0038, AC-12)
    if (query.error.status === 404 || query.error.errorCode === "NOT_FOUND") {
      return (
        <ErrorState
          headingLevel="h1"
          title="Không tìm thấy phiếu"
          description="Phiếu không tồn tại hoặc nằm ngoài phạm vi bạn được xem."
          actions={
            laCuDan ? (
              <Button asChild variant="outline">
                <Link href="/yeu-cau-ho-tro">Về danh sách phiếu</Link>
              </Button>
            ) : undefined
          }
        />
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không tải được chi tiết phiếu" error={query.error} onRetry={query.refetch} />
      </Card>
    );
  }

  const phieu = query.data;

  return (
    <>
      <PageHeader
        title={phieu.tieuDe}
        description={`Phiếu ${phieu.maTicket} của căn ${phieu.maCanHo}`}
        actions={
          laCuDan ? (
            <Button asChild variant="outline">
              <Link href="/yeu-cau-ho-tro">Về danh sách phiếu</Link>
            </Button>
          ) : undefined
        }
      />
      <div className="flex flex-col gap-6">
        <Card>
          <CardHeader>
            <h2 className="type-card-title">Thông tin phiếu</h2>
          </CardHeader>
          <CardContent>
            <KeyValueList items={thongTinPhieu(phieu)} />
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <h2 className="type-card-title">Mô tả chi tiết</h2>
          </CardHeader>
          <CardContent>
            <p className="type-body [overflow-wrap:anywhere] whitespace-pre-wrap">{phieu.moTaChiTiet}</p>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <h2 className="type-card-title">Tệp đính kèm</h2>
          </CardHeader>
          <CardContent>
            <TepDinhKemPhieuMuc maTicket={phieu.maTicket} tep={phieu.tepDinhKem} />
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <h2 className="type-card-title">Tiến độ xử lý</h2>
          </CardHeader>
          <CardContent>
            <DongThoiGian cacBuoc={phieu.dongThoiGian} />
          </CardContent>
        </Card>
      </div>
    </>
  );
}
