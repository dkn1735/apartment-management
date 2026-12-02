"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Banknote, Gauge, Info, ReceiptText } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { EmptyState } from "@/components/feedback/empty-state";
import { ErrorState } from "@/components/feedback/error-state";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { SectionHeader } from "@/components/layout/section-header";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCaption, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import type { ApiError } from "@/lib/api/api";
import { useHoSo } from "@/lib/auth/use-ho-so";
import { formatThangNam } from "@/lib/bieu-phi";
import { EMPTY_VALUE, formatNgay, formatNgayGio, formatSo, formatTien } from "@/lib/format";
import {
  chiTietThongBaoPhiQueryKey,
  layChiTietThongBaoPhi,
  NHAN_NGUON_DOAN,
  toneKetQuaDoiSoat,
  toneTrangThaiGiaoDich,
  toneTrangThaiPhatHanh,
  toneTrangThaiThanhToan,
  type GiaoDichDaNop,
  type ThongBaoPhiChiTiet,
} from "@/lib/thong-bao-phi";
import { MucGuiThongBao } from "./muc-gui-thong-bao";

type ChiTietThongBaoPhiViewProps = {
  /** Chế độ do trang truyền vào theo đường dẫn (spec 0025 AC-19), không suy ra từ dữ liệu `null`. */
  cheDo?: "nhan-vien" | "cu-dan";
};

function hienThiNguoiNop(gd: GiaoDichDaNop): string {
  if (gd.hoTenNguoiNop && gd.maCuDan) return `${gd.hoTenNguoiNop} (${gd.maCuDan})`;
  return gd.hoTenNguoiNop ?? gd.maCuDan ?? EMPTY_VALUE;
}

/**
 * Màn hình chi tiết một thông báo phí (spec 0024 AC-16, AC-23; spec 0025 AC-17, AC-19).
 */
export function ChiTietThongBaoPhiView({ cheDo = "nhan-vien" }: ChiTietThongBaoPhiViewProps) {
  const laCuDan = cheDo === "cu-dan";
  const duongDanGoc = laCuDan ? "/phi-cua-toi" : "/thong-bao-phi";
  const hoSo = useHoSo();
  const laKeToan = !laCuDan && (hoSo.data?.vaiTro?.includes("KE_TOAN") ?? false);
  const coQuyenBienNhan = laCuDan || (hoSo.data?.vaiTro?.includes("KE_TOAN") ?? false);

  const params = useParams<{ maThongBaoPhi: string }>();
  const maThongBaoPhi = decodeURIComponent(params.maThongBaoPhi ?? "");

  const query = useQuery<ThongBaoPhiChiTiet, ApiError>({
    queryKey: chiTietThongBaoPhiQueryKey(maThongBaoPhi, laCuDan),
    queryFn: () => layChiTietThongBaoPhi(maThongBaoPhi, { cuaToi: laCuDan }),
    enabled: maThongBaoPhi.length > 0,
  });

  if (query.isPending && !query.data) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải chi tiết thông báo phí</span>
        <Skeleton className="h-10 w-72" />
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-6 w-48" />
            <Skeleton className="h-32 w-full" />
          </CardContent>
        </Card>
        <Card>
          <CardContent className="flex flex-col gap-3 pt-6">
            <Skeleton className="h-6 w-48" />
            <Skeleton className="h-44 w-full" />
          </CardContent>
        </Card>
      </div>
    );
  }

  if (query.isError) {
    if (query.error.status === 404 || query.error.errorCode === "NOT_FOUND") {
      return (
        <ErrorState
          headingLevel="h1"
          title="Không tìm thấy thông báo phí"
          description={
            laCuDan
              ? "Thông báo phí không tồn tại hoặc không thuộc căn hộ bạn đang cư trú."
              : "Thông báo phí không tồn tại hoặc nằm ngoài phạm vi tòa nhà bạn phụ trách."
          }
          actions={
            <Button asChild variant="outline">
              <Link href={duongDanGoc}>Quay lại danh sách</Link>
            </Button>
          }
        />
      );
    }
    return (
      <Card>
        <QueryErrorState title="Không tải được chi tiết thông báo phí" error={query.error} onRetry={query.refetch} />
      </Card>
    );
  }

  if (!query.data) return null;

  const data = query.data;
  const kyHienThi = formatThangNam(data.kyTinhPhi);
  const dangNoDong = data.trangThaiThanhToan === "Nợ đọng" && data.soNgayQuaHan != null;

  const thongTinChung = [
    { label: "Căn hộ", value: data.maCanHo },
    { label: "Tòa nhà", value: data.maToaNha },
    { label: "Kỳ tính phí", value: kyHienThi },
    { label: "Ngày phát hành", value: formatNgay(data.ngayPhatHanh) },
    { label: "Hạn thanh toán", value: formatNgay(data.hanThanhToan) },
    { label: "Tổng tiền phải thu", value: formatTien(data.tongTienPhaiThu) },
    { label: "Đã thu", value: formatTien(data.soTienDaThu) },
    { label: "Dư nợ", value: formatTien(data.duNoConLai) },
    {
      label: "Trạng thái phát hành",
      value: <StatusBadge tone={toneTrangThaiPhatHanh(data.trangThaiPhatHanh)}>{data.trangThaiPhatHanh}</StatusBadge>,
    },
    {
      label: "Trạng thái thanh toán",
      value: (
        <div className="flex flex-wrap items-center gap-2">
          <StatusBadge tone={toneTrangThaiThanhToan(data.trangThaiThanhToan)}>{data.trangThaiThanhToan}</StatusBadge>
          {dangNoDong && <span className="type-ui text-destructive">Quá hạn {data.soNgayQuaHan} ngày</span>}
        </div>
      ),
    },
    ...(laCuDan ? [] : [{ label: "Người tính", value: data.hoTenKeToan ?? EMPTY_VALUE }]),
    { label: "Lúc tính", value: formatNgayGio(data.tinhLuc) },
    ...(laCuDan
      ? []
      : [
          { label: "Người phát hành", value: data.hoTenKeToanPhatHanh ?? EMPTY_VALUE },
          { label: "Lúc phát hành", value: formatNgayGio(data.phatHanhLuc) },
        ]),
  ];

  return (
    <>
      <div className="mb-4">
        <Link
          href={duongDanGoc}
          className="inline-flex items-center gap-1.5 type-ui text-primary underline underline-offset-4 hover:text-primary-hover"
        >
          <ArrowLeft aria-hidden="true" className="size-4" />
          Quay lại danh sách
        </Link>
      </div>

      <PageHeader
        title={`Thông báo phí ${data.maThongBaoPhi}`}
        description={`Căn hộ ${data.maCanHo} · Tòa ${data.maToaNha} · Kỳ ${kyHienThi}`}
        actions={
          laKeToan && data.trangThaiPhatHanh !== "Bản nháp" && data.tongTienPhaiThu > 0 && data.duNoConLai > 0 ? (
            <Button asChild variant="primary">
              <Link
                href={`/doi-soat/lap-phieu?maCanHo=${encodeURIComponent(data.maCanHo)}&maThongBaoPhi=${encodeURIComponent(data.maThongBaoPhi)}`}
              >
                <Banknote aria-hidden="true" className="size-4" />
                Thu tiền mặt
              </Link>
            </Button>
          ) : undefined
        }
      />

      <div className="flex flex-col gap-6">
        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Thông tin chung" as="h2" />
            <KeyValueList variant="striped" items={thongTinChung} />
          </CardContent>
        </Card>

        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Chi tiết các khoản phí" as="h2" />
            <div className="overflow-x-auto rounded-md border">
              <Table>
                <TableCaption className="sr-only">Chi tiết các khoản phí của {data.maThongBaoPhi}</TableCaption>
                <TableHeader>
                  <TableRow>
                    <TableHead scope="col">Khoản</TableHead>
                    <TableHead scope="col" className="text-right">
                      Số lượng
                    </TableHead>
                    <TableHead scope="col" className="text-right">
                      Đơn giá
                    </TableHead>
                    <TableHead scope="col" className="text-right">
                      Thành tiền
                    </TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {data.dong.map((dong) => (
                    <TableRow key={dong.thuTu}>
                      <TableCell>
                        <div className="flex flex-col gap-1">
                          <span className="font-medium">{dong.tenKhoanMuc}</span>
                          {dong.ghiChu && (
                            <p className="flex items-start gap-1.5 type-caption text-muted-foreground">
                              <Info aria-hidden="true" className="mt-0.5 size-3.5 shrink-0" />
                              <span>{dong.ghiChu}</span>
                            </p>
                          )}
                        </div>
                      </TableCell>
                      <TableCell className="text-right">
                        {formatSo(dong.soLuong)} {dong.donViTinh}
                      </TableCell>
                      <TableCell className="text-right">{formatTien(dong.donGia)}</TableCell>
                      <TableCell className="text-right font-medium">{formatTien(dong.thanhTien)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
                <tfoot className="border-t bg-muted font-medium">
                  <TableRow>
                    <TableCell colSpan={3} className="font-medium">
                      Tổng cộng
                    </TableCell>
                    <TableCell className="text-right font-medium">{formatTien(data.tongTienPhaiThu)}</TableCell>
                  </TableRow>
                </tfoot>
              </Table>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Đoạn tiêu thụ đã tính" as="h2" />
            {data.doan.length === 0 ? (
              <EmptyState
                icon={Gauge}
                title="Không có đoạn tiêu thụ điện, nước"
                description="Thông báo phí kỳ này không phát sinh đoạn chỉ số điện hoặc nước nào."
              />
            ) : (
              <div className="overflow-x-auto rounded-md border">
                <Table>
                  <TableCaption className="sr-only">Đoạn tiêu thụ đã tính của {data.maThongBaoPhi}</TableCaption>
                  <TableHeader>
                    <TableRow>
                      <TableHead scope="col">Mã đồng hồ</TableHead>
                      <TableHead scope="col">Loại đồng hồ</TableHead>
                      <TableHead scope="col">Nguồn</TableHead>
                      {!laCuDan && <TableHead scope="col">Mã bản ghi</TableHead>}
                      <TableHead scope="col" className="text-right">
                        Lượng tiêu thụ
                      </TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.doan.map((doan, idx) => {
                      const donVi = doan.loaiDongHo === "Điện" ? "kWh" : "m³";
                      return (
                        <TableRow key={`${doan.maDongHo}-${doan.nguon}-${idx}`}>
                          <TableCell className="font-medium">{doan.maDongHo}</TableCell>
                          <TableCell>{doan.loaiDongHo}</TableCell>
                          <TableCell>{NHAN_NGUON_DOAN[doan.nguon]}</TableCell>
                          {!laCuDan && <TableCell>{doan.maBanGhi ?? EMPTY_VALUE}</TableCell>}
                          <TableCell className="text-right">
                            {formatSo(doan.luongTieuThu)} {donVi}
                          </TableCell>
                        </TableRow>
                      );
                    })}
                  </TableBody>
                </Table>
              </div>
            )}
          </CardContent>
        </Card>

        <Card>
          <CardContent className="pt-6">
            <SectionHeader title="Lịch sử nộp" as="h2" />
            {data.lichSuNop.length === 0 ? (
              <EmptyState
                icon={ReceiptText}
                title="Chưa có giao dịch nộp tiền"
                description="Thông báo phí này chưa ghi nhận giao dịch nộp tiền nào."
              />
            ) : (
              <div className="overflow-x-auto rounded-md border">
                <Table>
                  <TableCaption className="sr-only">Lịch sử nộp của {data.maThongBaoPhi}</TableCaption>
                  <TableHeader>
                    <TableRow>
                      <TableHead scope="col">Mã giao dịch</TableHead>
                      <TableHead scope="col">Số phiếu</TableHead>
                      <TableHead scope="col">Thời gian</TableHead>
                      <TableHead scope="col" className="text-right">
                        Số tiền
                      </TableHead>
                      <TableHead scope="col">Phương thức</TableHead>
                      <TableHead scope="col">Trạng thái</TableHead>
                      {!laCuDan && <TableHead scope="col">Đối soát</TableHead>}
                      {!laCuDan && <TableHead scope="col">Người nộp</TableHead>}
                      {coQuyenBienNhan && <TableHead scope="col">Biên nhận</TableHead>}
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {data.lichSuNop.map((gd) => (
                      <TableRow key={gd.maGiaoDich}>
                        <TableCell className="font-medium">{gd.maGiaoDich}</TableCell>
                        <TableCell>
                          {gd.soPhieu ? (
                            laKeToan ? (
                              <Link
                                href={`/doi-soat/phieu/${encodeURIComponent(gd.soPhieu)}`}
                                className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
                              >
                                {gd.soPhieu}
                              </Link>
                            ) : (
                              gd.soPhieu
                            )
                          ) : (
                            EMPTY_VALUE
                          )}
                        </TableCell>
                        <TableCell>{formatNgayGio(gd.thoiGianGiaoDich)}</TableCell>
                        <TableCell className="text-right font-medium">{formatTien(gd.soTien)}</TableCell>
                        <TableCell>{gd.phuongThucThanhToan}</TableCell>
                        <TableCell>
                          <StatusBadge tone={toneTrangThaiGiaoDich(gd.trangThaiGiaoDich)}>
                            {gd.trangThaiGiaoDich}
                          </StatusBadge>
                        </TableCell>
                        {!laCuDan && (
                          <TableCell>
                            {gd.ketQuaDoiSoat ? (
                              <StatusBadge tone={toneKetQuaDoiSoat(gd.ketQuaDoiSoat)}>{gd.ketQuaDoiSoat}</StatusBadge>
                            ) : (
                              EMPTY_VALUE
                            )}
                          </TableCell>
                        )}
                        {!laCuDan && <TableCell>{hienThiNguoiNop(gd)}</TableCell>}
                        {coQuyenBienNhan && (
                          <TableCell>
                            {gd.trangThaiGiaoDich === "Thành công" ? (
                              <Link
                                href={`/bien-nhan/${encodeURIComponent(gd.maGiaoDich)}`}
                                className="font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
                              >
                                Biên nhận
                              </Link>
                            ) : (
                              EMPTY_VALUE
                            )}
                          </TableCell>
                        )}
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            )}
          </CardContent>
        </Card>

        {!laCuDan && <MucGuiThongBao data={data} laKeToan={laKeToan} />}
      </div>
    </>
  );
}
