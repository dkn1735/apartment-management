"use client";

import { ArrowRight, CheckCircle2, Info, Pencil } from "lucide-react";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardFooter, CardHeader } from "@/components/ui/card";
import { moTaAnhDongHo } from "@/lib/anh-chi-so";
import { formatChiSo, formatKyHienTai, toneTrangThaiGhi, type BanGhiChiSo, type DongHo } from "@/lib/chi-so";
import { EMPTY_VALUE, formatNgayGio } from "@/lib/format";
import { AnhMinhChungBanGhi } from "../anh-minh-chung-ban-ghi";
import { XacMinhDialog } from "../xac-minh-dialog";

type KetQuaBanGhiCardProps = {
  dongHo: DongHo;
  banGhi: BanGhiChiSo;
  loaiVuaLuu?: "ghi" | "sua" | "bao-su-co" | null;
  choPhepSua: boolean;
  choPhepXacMinh?: boolean;
  /** Chỉ Kỹ thuật và BQL xem được ảnh (spec 0021, AC-8). */
  choPhepXemAnh?: boolean;
  coNutTiepTheo: boolean;
  dangDiTiep: boolean;
  dangMoSua: boolean;
  onDongHoTiepTheo: () => void;
  onBatDauSua: () => void;
  onXacMinhThanhCong?: (banGhi: BanGhiChiSo) => void | Promise<void>;
  onTaiLaiThongTin?: () => void | Promise<void>;
};

/**
 * Hiển thị bản ghi chỉ số kỳ hiện tại, kết quả vừa lưu hoặc báo sự cố (spec 0018, AC-15, AC-17; spec 0019, AC-16; spec 0021, AC-14).
 */
export function KetQuaBanGhiCard({
  dongHo,
  banGhi,
  loaiVuaLuu = null,
  choPhepSua,
  choPhepXacMinh = false,
  choPhepXemAnh = false,
  coNutTiepTheo,
  dangDiTiep,
  dangMoSua,
  onDongHoTiepTheo,
  onBatDauSua,
  onXacMinhThanhCong,
  onTaiLaiThongTin,
}: KetQuaBanGhiCardProps) {
  const laDongHoLoi = banGhi.trangThaiGhi === "Chưa ghi nhận/Đồng hồ lỗi";
  const choXacMinh = banGhi.trangThaiGhi === "Chờ xác minh ngoại lệ";
  const daDuyet = banGhi.ketQuaXacMinh === "Đã duyệt";
  const biTuChoi = banGhi.ketQuaXacMinh === "Từ chối";
  const tieuDe = loaiVuaLuu ? "Đã lưu bản ghi kỳ này" : "Bản ghi chỉ số kỳ hiện tại";
  const kyHienTai = formatKyHienTai(banGhi.kyGhiChiSo) ?? banGhi.kyGhiChiSo;

  const items = [
    { label: "Kỳ ghi", value: kyHienTai },
    { label: "Chỉ số kỳ trước", value: formatChiSo(banGhi.chiSoKyTruoc) },
    {
      label: biTuChoi ? "Số bị từ chối" : "Chỉ số hiện tại",
      value: formatChiSo(banGhi.chiSoHienTai),
    },
    {
      label: "Lượng tiêu thụ",
      value: laDongHoLoi
        ? "Không ghi nhận được"
        : choXacMinh || banGhi.luongTieuThu === null
          ? "Chờ xác minh, chưa tính tiêu thụ"
          : formatChiSo(banGhi.luongTieuThu),
    },
    {
      label: "Trạng thái ghi",
      value: (
        <div className="flex flex-wrap items-center gap-2 sm:justify-end">
          <StatusBadge tone={toneTrangThaiGhi(banGhi.trangThaiGhi)}>{banGhi.trangThaiGhi}</StatusBadge>
          {banGhi.tangBatThuong && <StatusBadge tone="warning">Tăng bất thường</StatusBadge>}
          {daDuyet && banGhi.loaiNgoaiLe && (
            <StatusBadge tone="success">{`Đã duyệt: ${banGhi.loaiNgoaiLe}`}</StatusBadge>
          )}
          {biTuChoi && <StatusBadge tone="danger">Bị từ chối</StatusBadge>}
        </div>
      ),
    },
    ...(banGhi.loaiSuCo ? [{ label: "Loại sự cố", value: banGhi.loaiSuCo }] : []),
    ...(banGhi.ghiChu
      ? [
          {
            label: laDongHoLoi ? "Mô tả / ghi chú" : "Ghi chú",
            value: <span className="whitespace-pre-line">{banGhi.ghiChu}</span>,
          },
        ]
      : []),
    ...(banGhi.giaTriQuayVong !== null
      ? [{ label: "Giá trị quay vòng", value: formatChiSo(banGhi.giaTriQuayVong) }]
      : []),
    ...(banGhi.chiSoCuoiCu !== null
      ? [{ label: "Chỉ số cuối đồng hồ cũ", value: formatChiSo(banGhi.chiSoCuoiCu) }]
      : []),
    ...(banGhi.chiSoDauMoi !== null
      ? [{ label: "Chỉ số đầu đồng hồ mới", value: formatChiSo(banGhi.chiSoDauMoi) }]
      : []),
    ...(banGhi.xacMinhLuc
      ? [
          ...(banGhi.ghiChuXacMinh
            ? [
                {
                  label: "Ghi chú xác minh",
                  value: <span className="whitespace-pre-line">{banGhi.ghiChuXacMinh}</span>,
                },
              ]
            : []),
          {
            label: "Người xác minh",
            value: `${banGhi.hoTenNguoiXacMinh ?? EMPTY_VALUE} · ${formatNgayGio(banGhi.xacMinhLuc)}`,
          },
        ]
      : []),
    {
      label: "Người ghi",
      value: `${banGhi.hoTenNguoiGhi} · ${formatNgayGio(banGhi.thoiGianGhi)}`,
    },
    ...(banGhi.suaLuc
      ? [
          {
            label: "Cập nhật gần nhất",
            value: `${banGhi.hoTenNguoiSua ?? EMPTY_VALUE} · ${formatNgayGio(banGhi.suaLuc)}`,
          },
          ...(banGhi.lyDoChinhSua
            ? [{ label: "Lý do chỉnh sửa", value: <span className="whitespace-pre-line">{banGhi.lyDoChinhSua}</span> }]
            : []),
        ]
      : []),
  ];

  const hienNutXacMinh = choPhepXacMinh && choXacMinh;

  return (
    <Card className="max-w-2xl">
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="type-card-title">{tieuDe}</h2>
          <span className="type-caption text-muted-foreground">{banGhi.maBanGhi}</span>
        </div>
      </CardHeader>
      <CardContent className="gap-4">
        {loaiVuaLuu === "bao-su-co" && (
          <Alert tone={banGhi.loaiSuCo === "Đứt niêm phong" ? "warning" : "info"} role="status">
            <CheckCircle2 aria-hidden="true" />
            <AlertTitle>
              {banGhi.loaiSuCo === "Đứt niêm phong"
                ? "Chờ BQL xác minh"
                : `Đã báo sự cố: ${banGhi.loaiSuCo ?? "Đồng hồ lỗi"}`}
            </AlertTitle>
            <AlertDescription>
              {banGhi.loaiSuCo === "Đứt niêm phong"
                ? "Bản ghi đứt niêm phong luôn chờ BQL xác minh."
                : "Bạn có thể chuyển sang đồng hồ tiếp theo."}
            </AlertDescription>
          </Alert>
        )}

        {(loaiVuaLuu === "ghi" || loaiVuaLuu === "sua") && (
          <Alert tone={choXacMinh || banGhi.tangBatThuong ? "warning" : "success"} role="status">
            <CheckCircle2 aria-hidden="true" />
            <AlertTitle>
              {choXacMinh
                ? "Chờ xác minh, chưa tính tiêu thụ"
                : banGhi.tangBatThuong
                  ? `Đã ghi nhận lượng tiêu thụ ${formatChiSo(banGhi.luongTieuThu)} (tăng bất thường)`
                  : `Lượng tiêu thụ kỳ này: ${formatChiSo(banGhi.luongTieuThu)}`}
            </AlertTitle>
            <AlertDescription>
              {choXacMinh
                ? "Bản ghi đã lưu ở trạng thái chờ xác minh ngoại lệ."
                : "Bạn có thể chuyển sang đồng hồ tiếp theo hoặc bấm Sửa nếu phát hiện nhầm lẫn."}
            </AlertDescription>
          </Alert>
        )}

        {choXacMinh && banGhi.loaiSuCo === "Đứt niêm phong" && loaiVuaLuu !== "bao-su-co" && (
          <Alert tone="info">
            <Info aria-hidden="true" />
            <AlertDescription>Bản ghi đứt niêm phong luôn chờ BQL xác minh.</AlertDescription>
          </Alert>
        )}

        <KeyValueList variant="striped" items={items} />

        {choPhepXemAnh && banGhi.maTepAnh && (
          <div className="flex flex-col gap-2">
            <h3 className="type-ui font-medium">Ảnh đồng hồ</h3>
            <AnhMinhChungBanGhi
              maBanGhi={banGhi.maBanGhi}
              maTepAnh={banGhi.maTepAnh}
              moTa={moTaAnhDongHo(banGhi.maDongHo, banGhi.kyGhiChiSo)}
            />
          </div>
        )}
      </CardContent>
      {(coNutTiepTheo || choPhepSua || hienNutXacMinh) && (
        <CardFooter className="flex flex-wrap gap-3">
          {coNutTiepTheo && (
            <Button type="button" size="lg" loading={dangDiTiep} onClick={onDongHoTiepTheo}>
              Đồng hồ tiếp theo
              <ArrowRight aria-hidden="true" />
            </Button>
          )}
          {hienNutXacMinh && (
            <XacMinhDialog
              banGhi={banGhi}
              dongHo={dongHo}
              triggerSize="lg"
              onThanhCong={onXacMinhThanhCong}
              onTaiLai={onTaiLaiThongTin}
            />
          )}
          {choPhepSua && (
            <Button type="button" variant="outline" size="lg" loading={dangMoSua} onClick={onBatDauSua}>
              <Pencil aria-hidden="true" />
              {laDongHoLoi ? "Ghi lại chỉ số" : "Sửa"}
            </Button>
          )}
        </CardFooter>
      )}
    </Card>
  );
}
