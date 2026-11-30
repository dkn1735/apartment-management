"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, Info } from "lucide-react";
import Link from "next/link";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import { useState } from "react";
import { KeyValueList } from "@/components/data/key-value-list";
import { StatusBadge } from "@/components/data/status-badge";
import { ErrorState } from "@/components/feedback/error-state";
import { notifyInfo, notifySuccess } from "@/components/feedback/notify";
import { QueryErrorState } from "@/components/feedback/query-error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { api, client, type ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { useHoSo } from "@/lib/auth/use-ho-so";
import {
  chonDongHoTiepTheo,
  duocGhiChiSo,
  duocSuaChiSo,
  duocXacMinhChiSo,
  formatChiSo,
  formatKyHienTai,
  khoaThongTinGhiChiSo,
  lamMoiDongHo,
  layThongTinGhiChiSo,
  LOAI_DONG_HO,
  toneLoaiDongHo,
  toneTrangThaiDongHo,
  type BanGhiChiSo,
  type DongHo,
  type LoaiDongHo,
  type ThongTinGhiChiSo,
} from "@/lib/chi-so";
import { EMPTY_VALUE } from "@/lib/format";
import { FormBaoSuCo } from "./form-bao-su-co";
import { FormGhiSuaChiSo } from "./form-ghi-sua-chi-so";
import { KetQuaBanGhiCard } from "./ket-qua-ban-ghi-card";

function taoQueryDanhSach(maToaNha?: string, loaiDongHo?: LoaiDongHo, q?: string, hetDanhSach?: boolean): string {
  const params = new URLSearchParams();
  if (maToaNha) params.set("maToaNha", maToaNha);
  if (loaiDongHo) params.set("loaiDongHo", loaiDongHo);
  if (q) params.set("q", q);
  if (hetDanhSach) params.set("hetDanhSach", "1");
  const qs = params.toString();
  return qs ? `?${qs}` : "";
}

/**
 * Trang ghi, sửa, báo sự cố và xác minh chỉ số một đồng hồ `/chi-so/[maDongHo]` (spec 0018, spec 0019 AC-16).
 */
export function ChiTietGhiChiSoView() {
  const params = useParams<{ maDongHo: string }>();
  const maDongHo = decodeURIComponent(params.maDongHo).normalize("NFC").trim().toUpperCase();
  const router = useRouter();
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const vaiTro = useHoSo().data?.vaiTro;

  const urlMaToaNha = searchParams.get("maToaNha")?.normalize("NFC").trim() || undefined;
  const urlLoai = searchParams.get("loaiDongHo")?.normalize("NFC").trim() || undefined;
  const urlLoaiDongHo: LoaiDongHo | undefined = LOAI_DONG_HO.includes(urlLoai as LoaiDongHo)
    ? (urlLoai as LoaiDongHo)
    : undefined;
  const urlQ = searchParams.get("q")?.normalize("NFC").trim() || undefined;

  const laKyThuat = duocGhiChiSo(vaiTro);
  const coQuyenSua = duocSuaChiSo(vaiTro);
  const laBql = duocXacMinhChiSo(vaiTro);

  const [banGhiVuaLuu, setBanGhiVuaLuu] = useState<BanGhiChiSo | null>(null);
  const [loaiVuaLuu, setLoaiVuaLuu] = useState<"ghi" | "sua" | "bao-su-co" | null>(null);
  const [dangSua, setDangSua] = useState(false);
  const [dangBaoSuCo, setDangBaoSuCo] = useState(false);
  const [dangMoSua, setDangMoSua] = useState(false);
  const [dangDiTiep, setDangDiTiep] = useState(false);
  const [loiDiTiep, setLoiDiTiep] = useState<string | null>(null);

  const thongTinQuery = useQuery<ThongTinGhiChiSo, ApiError>({
    queryKey: khoaThongTinGhiChiSo(maDongHo),
    queryFn: () => layThongTinGhiChiSo(maDongHo),
  });

  const qsQuayLai = taoQueryDanhSach(urlMaToaNha, urlLoaiDongHo, urlQ);
  const duongDanQuayLai = laKyThuat ? `/chi-so/ghi${qsQuayLai}` : "/chi-so";
  const nhanQuayLai = laKyThuat ? "Danh sách ghi chỉ số" : "Danh sách đồng hồ";
  const nutQuayLai = (
    <Button asChild variant="outline">
      <Link href={duongDanQuayLai}>
        <ArrowLeft aria-hidden="true" />
        {nhanQuayLai}
      </Link>
    </Button>
  );

  if (thongTinQuery.isPending) {
    return (
      <div aria-busy="true" className="flex flex-col gap-6">
        <span className="sr-only">Đang tải</span>
        <Skeleton className="h-10 w-64" />
        <Skeleton className="h-56 max-w-2xl" />
        <Skeleton className="h-72 max-w-2xl" />
      </div>
    );
  }

  if (thongTinQuery.isError) {
    return thongTinQuery.error.errorCode === "NOT_FOUND" ? (
      <ErrorState
        headingLevel="h1"
        title="Không tìm thấy đồng hồ"
        description="Đồng hồ không tồn tại hoặc nằm ngoài phạm vi tòa nhà bạn phụ trách."
        actions={nutQuayLai}
      />
    ) : (
      <QueryErrorState
        headingLevel="h1"
        title="Không tải được thông tin đồng hồ"
        error={thongTinQuery.error}
        onRetry={() => thongTinQuery.refetch()}
        retrying={thongTinQuery.isFetching}
      />
    );
  }

  const thongTin = thongTinQuery.data;
  const { dongHo } = thongTin;
  const banGhiHienTai = thongTin.banGhiKyHienTai;
  const banGhiHienThi = banGhiVuaLuu ?? banGhiHienTai;
  const daNgung = dongHo.trangThaiDongHo !== "Đang hoạt động";
  const daDuyet = banGhiHienThi?.ketQuaXacMinh === "Đã duyệt";
  const suaDuoc =
    !daNgung &&
    coQuyenSua &&
    !daDuyet &&
    (banGhiHienThi?.trangThaiGhi === "Đã ghi nhận" ||
      banGhiHienThi?.trangThaiGhi === "Chờ xác minh ngoại lệ" ||
      banGhiHienThi?.trangThaiGhi === "Chưa ghi nhận/Đồng hồ lỗi");

  const noiLap = dongHo.maCanHo ? `Căn hộ ${dongHo.maCanHo}` : (dongHo.tenKhuVuc ?? dongHo.maKhuVuc ?? EMPTY_VALUE);
  const kyHienTaiHienThi = formatKyHienTai(thongTin.kyHienTai) ?? thongTin.kyHienTai;
  const kyTruocHienThi = thongTin.kyTruoc ? `Kỳ ${formatKyHienTai(thongTin.kyTruoc)}` : "Chỉ số ban đầu";
  const chiSoKyTruocHienThi = banGhiHienTai ? banGhiHienTai.chiSoKyTruoc : thongTin.chiSoKyTruoc;

  async function taiLaiThongTin() {
    setBanGhiVuaLuu(null);
    setDangBaoSuCo(false);
    await thongTinQuery.refetch();
  }

  async function xuLyThanhCong(ketQua: BanGhiChiSo, loai: "ghi" | "sua" | "bao-su-co") {
    setBanGhiVuaLuu(ketQua);
    setLoaiVuaLuu(loai);
    setDangSua(false);
    setDangBaoSuCo(false);
    lamMoiDongHo(queryClient);
    await thongTinQuery.refetch();
    if (loai === "bao-su-co") {
      notifySuccess("Đã gửi báo sự cố đồng hồ");
    } else {
      notifySuccess(loai === "sua" ? "Đã cập nhật chỉ số" : "Đã ghi nhận chỉ số");
    }
  }

  async function xuLyXacMinhThanhCong(ketQua: BanGhiChiSo) {
    setBanGhiVuaLuu(ketQua);
    setLoaiVuaLuu(null);
    await thongTinQuery.refetch();
  }

  async function moFormSua() {
    setDangMoSua(true);
    try {
      await thongTinQuery.refetch();
      setBanGhiVuaLuu(null);
      setLoaiVuaLuu(null);
      setDangSua(true);
    } finally {
      setDangMoSua(false);
    }
  }

  async function diTiep(laBoQua: boolean) {
    setDangDiTiep(true);
    setLoiDiTiep(null);
    const coQueryUrl = Boolean(urlMaToaNha || urlLoaiDongHo || urlQ);
    const maToaLoc = coQueryUrl ? urlMaToaNha : dongHo.maToaNha;
    const loaiLoc = coQueryUrl ? urlLoaiDongHo : undefined;
    const qLoc = coQueryUrl ? urlQ : undefined;
    const qsGiuNguyen = taoQueryDanhSach(maToaLoc, loaiLoc, qLoc);

    try {
      const trang = await api<PageResponse<DongHo>>(
        client.GET("/api/v1/meters", {
          params: {
            query: {
              maToaNha: maToaLoc,
              loaiDongHo: loaiLoc,
              q: qLoc,
              tinhTrangKy: ["Chưa ghi"],
              size: "100",
              sort: "noiLap,asc",
            },
          },
        }),
      );
      const keTiep = chonDongHoTiepTheo(trang.items, dongHo);
      if (keTiep) {
        router.push(`/chi-so/${keTiep.maDongHo}${qsGiuNguyen}`);
        return;
      }
      notifyInfo("Đã ghi hết đồng hồ theo bộ lọc này");
      router.push(laKyThuat ? `/chi-so/ghi${taoQueryDanhSach(maToaLoc, loaiLoc, qLoc, laBoQua)}` : "/chi-so");
    } catch {
      setLoiDiTiep("Không tải được đồng hồ tiếp theo do lỗi kết nối. Vui lòng thử lại.");
    } finally {
      setDangDiTiep(false);
    }
  }

  let phanHanhDong;
  if (daNgung) {
    phanHanhDong = (
      <div className="flex flex-col gap-4">
        <Alert tone="info" className="max-w-2xl">
          <Info aria-hidden="true" />
          <AlertTitle>Đồng hồ đã ngừng sử dụng</AlertTitle>
          <AlertDescription>
            Đồng hồ này không còn hoạt động nên không thể ghi mới hoặc chỉnh sửa chỉ số.
          </AlertDescription>
        </Alert>
        {banGhiHienThi && (
          <KetQuaBanGhiCard
            dongHo={dongHo}
            banGhi={banGhiHienThi}
            choPhepSua={false}
            choPhepXacMinh={laBql}
            choPhepXemAnh={coQuyenSua}
            coNutTiepTheo={false}
            dangDiTiep={false}
            dangMoSua={false}
            onDongHoTiepTheo={() => void diTiep(false)}
            onBatDauSua={() => void moFormSua()}
            onXacMinhThanhCong={xuLyXacMinhThanhCong}
            onTaiLaiThongTin={taiLaiThongTin}
          />
        )}
      </div>
    );
  } else if (dangSua && banGhiHienThi) {
    phanHanhDong = (
      <FormGhiSuaChiSo
        key={`sua-${banGhiHienThi.maBanGhi}-${banGhiHienThi.suaLuc ?? banGhiHienThi.thoiGianGhi}`}
        mode="sua"
        dongHo={dongHo}
        kyHienTai={thongTin.kyHienTai}
        chiSoKyTruoc={banGhiHienThi.chiSoKyTruoc}
        mucSoSanh={thongTin.mucSoSanh}
        banGhiHienTai={banGhiHienThi}
        onThanhCong={(ketQua) => void xuLyThanhCong(ketQua, "sua")}
        onTaiLaiThongTin={taiLaiThongTin}
        onHuySua={() => setDangSua(false)}
      />
    );
  } else if (banGhiHienThi) {
    phanHanhDong = (
      <KetQuaBanGhiCard
        dongHo={dongHo}
        banGhi={banGhiHienThi}
        loaiVuaLuu={loaiVuaLuu}
        choPhepSua={suaDuoc}
        choPhepXacMinh={laBql}
        choPhepXemAnh={coQuyenSua}
        coNutTiepTheo={Boolean(banGhiVuaLuu) || laKyThuat}
        dangDiTiep={dangDiTiep}
        dangMoSua={dangMoSua}
        onDongHoTiepTheo={() => void diTiep(false)}
        onBatDauSua={() => void moFormSua()}
        onXacMinhThanhCong={xuLyXacMinhThanhCong}
        onTaiLaiThongTin={taiLaiThongTin}
      />
    );
  } else if (laKyThuat && dangBaoSuCo) {
    phanHanhDong = (
      <FormBaoSuCo
        dongHo={dongHo}
        kyHienTai={thongTin.kyHienTai}
        onThanhCong={(ketQua) => void xuLyThanhCong(ketQua, "bao-su-co")}
        onDaTonTaiHoacSaiKy={taiLaiThongTin}
        onHuy={() => setDangBaoSuCo(false)}
      />
    );
  } else if (laKyThuat) {
    phanHanhDong = (
      <FormGhiSuaChiSo
        key={`ghi-${dongHo.maDongHo}-${thongTin.kyHienTai}`}
        mode="ghi"
        dongHo={dongHo}
        kyHienTai={thongTin.kyHienTai}
        chiSoKyTruoc={thongTin.chiSoKyTruoc}
        mucSoSanh={thongTin.mucSoSanh}
        dangBoQua={dangDiTiep}
        onThanhCong={(ketQua) => void xuLyThanhCong(ketQua, "ghi")}
        onTaiLaiThongTin={taiLaiThongTin}
        onBoQua={() => void diTiep(true)}
        onBaoSuCo={() => setDangBaoSuCo(true)}
      />
    );
  } else {
    phanHanhDong = (
      <Alert tone="info" className="max-w-2xl">
        <Info aria-hidden="true" />
        <AlertTitle>Chưa có bản ghi chỉ số kỳ {kyHienTaiHienThi}</AlertTitle>
        <AlertDescription>
          Chỉ kỹ thuật viên mới có quyền ghi chỉ số mới cho đồng hồ chưa ghi trong kỳ.
        </AlertDescription>
      </Alert>
    );
  }

  return (
    <>
      <PageHeader
        title={`Đồng hồ ${dongHo.maDongHo}`}
        description={`${noiLap} · Tòa ${dongHo.maToaNha} · Kỳ ${kyHienTaiHienThi}`}
        actions={nutQuayLai}
      />

      <div className="flex flex-col gap-6">
        <Card className="max-w-2xl">
          <CardHeader>
            <h2 className="type-card-title">Thông tin đồng hồ</h2>
          </CardHeader>
          <CardContent>
            <KeyValueList
              variant="divided"
              items={[
                {
                  label: "Loại đồng hồ",
                  value: <StatusBadge tone={toneLoaiDongHo(dongHo.loaiDongHo)}>{dongHo.loaiDongHo}</StatusBadge>,
                },
                { label: "Nơi lắp", value: `${noiLap} (Tòa ${dongHo.maToaNha})` },
                { label: "Vị trí lắp đặt", value: dongHo.viTriLapDat },
                { label: "Số seri", value: dongHo.soSeri ?? EMPTY_VALUE },
                {
                  label: "Trạng thái đồng hồ",
                  value: (
                    <StatusBadge tone={toneTrangThaiDongHo(dongHo.trangThaiDongHo)}>
                      {dongHo.trangThaiDongHo}
                    </StatusBadge>
                  ),
                },
                { label: "Kỳ hiện tại", value: kyHienTaiHienThi },
                {
                  label: "Chỉ số kỳ trước",
                  value: `${formatChiSo(chiSoKyTruocHienThi)} (${kyTruocHienThi})`,
                },
                ...(thongTin.mucSoSanh !== null
                  ? [{ label: "Mức tiêu thụ trung bình", value: formatChiSo(thongTin.mucSoSanh) }]
                  : []),
              ]}
            />
          </CardContent>
        </Card>

        {loiDiTiep && (
          <Alert tone="danger" role="alert" className="max-w-2xl">
            <AlertDescription className="flex flex-wrap items-center justify-between gap-2">
              <span>{loiDiTiep}</span>
              <Button type="button" size="sm" variant="outline" onClick={() => void diTiep(false)}>
                Thử lại
              </Button>
            </AlertDescription>
          </Alert>
        )}

        {phanHanhDong}
      </div>
    </>
  );
}
