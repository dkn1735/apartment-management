"use client";

import { TriangleAlert } from "lucide-react";
import Link from "next/link";
import { StatusBadge } from "@/components/data/status-badge";
import { SectionHeader } from "@/components/layout/section-header";
import { Alert, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import {
  formatGiaKhoan,
  formatThangNam,
  KHOAN_GUI_XE,
  NHAN_KHOAN,
  toneTrangThaiBieuPhi,
  type DanhMucBieuPhiResponse,
  type KhoanBieuPhi,
  type KhoanBieuPhiResponse,
  type PhienBanBieuPhiResponse,
} from "@/lib/bieu-phi";
import { BangBacGia } from "./bang-bac-gia";

type DanhMucBieuPhiProps = {
  danhMuc: DanhMucBieuPhiResponse;
  laKeToan: boolean;
  onYeuCauHuy: (phienBan: PhienBanBieuPhiResponse) => void;
};

function timKhoan(danhMuc: DanhMucBieuPhiResponse, ma: KhoanBieuPhi): KhoanBieuPhiResponse | undefined {
  return danhMuc.khoan.find((item) => item.khoan === ma);
}

function LinkDoiGia({ khoan, tenKhoan }: { khoan: KhoanBieuPhi; tenKhoan: string }) {
  return (
    <Link
      href={`/bieu-phi/ban-hanh?khoan=${khoan}`}
      aria-label={`Đổi giá ${tenKhoan}`}
      className="type-ui font-medium text-primary underline underline-offset-4 hover:text-primary-hover"
    >
      Đổi giá
    </Link>
  );
}

function NutHuyPhienBan({
  phienBan,
  laKeToan,
  onYeuCauHuy,
}: {
  phienBan: PhienBanBieuPhiResponse;
  laKeToan: boolean;
  onYeuCauHuy: (phienBan: PhienBanBieuPhiResponse) => void;
}) {
  if (!laKeToan || !phienBan.coTheHuy) {
    return null;
  }
  return (
    <Button
      type="button"
      variant="outline"
      size="sm"
      onClick={() => onYeuCauHuy(phienBan)}
      aria-label={`Hủy biểu phí ${phienBan.tenBieuPhi} từ ${formatThangNam(phienBan.thangHieuLuc)}`}
    >
      Hủy
    </Button>
  );
}

function ThongTinChuaCauHinh({ laKeToan }: { laKeToan: boolean }) {
  return (
    <div className="flex flex-col gap-2">
      <p className="type-ui text-muted-foreground">Chưa cấu hình</p>
      {laKeToan && (
        <Alert tone="warning">
          <TriangleAlert aria-hidden="true" />
          <AlertTitle>Khoản này chưa có giá, kỳ tính phí sẽ thiếu khoản này</AlertTitle>
        </Alert>
      )}
    </div>
  );
}

function DanhSachSapApDung({
  sapApDung,
  khoan,
  hienBangBac,
  laKeToan,
  onYeuCauHuy,
}: {
  sapApDung: readonly PhienBanBieuPhiResponse[];
  khoan: KhoanBieuPhi;
  hienBangBac: boolean;
  laKeToan: boolean;
  onYeuCauHuy: (phienBan: PhienBanBieuPhiResponse) => void;
}) {
  if (sapApDung.length === 0) {
    return null;
  }

  return (
    <div className="flex flex-col gap-3 border-t pt-4">
      <p className="type-caption font-medium text-foreground">Giá sắp áp dụng</p>
      <ul className="flex flex-col gap-3">
        {sapApDung.map((pb) => (
          <li key={pb.maBieuPhi} className="flex flex-col gap-2 rounded-md border bg-muted p-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                <StatusBadge tone={toneTrangThaiBieuPhi(pb.trangThai)}>{pb.trangThai}</StatusBadge>
                <span className="type-ui font-medium">Từ {formatThangNam(pb.thangHieuLuc)}</span>
                {!hienBangBac && (
                  <span className="type-ui font-semibold text-foreground">{formatGiaKhoan(pb.donGia, khoan)}</span>
                )}
              </div>
              <NutHuyPhienBan phienBan={pb} laKeToan={laKeToan} onYeuCauHuy={onYeuCauHuy} />
            </div>
            {hienBangBac && (
              <BangBacGia
                khoan={khoan}
                bacGia={pb.bacGia}
                caption={`Bậc giá ${pb.tenBieuPhi} áp dụng từ ${formatThangNam(pb.thangHieuLuc)}`}
              />
            )}
            {pb.canCu && <p className="type-caption text-muted-foreground">Căn cứ: {pb.canCu}</p>}
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Hiển thị 7 khoản biểu phí theo 3 nhóm: Phí quản lý, Phí gửi xe, Điện và Nước (spec 0023, AC-13, AC-14). */
export function DanhMucBieuPhi({ danhMuc, laKeToan, onYeuCauHuy }: DanhMucBieuPhiProps) {
  const phiQuanLy = timKhoan(danhMuc, "PHI_QUAN_LY");
  const cacKhoanGuiXe = KHOAN_GUI_XE.map((ma) => timKhoan(danhMuc, ma)).filter((item): item is KhoanBieuPhiResponse =>
    Boolean(item),
  );
  const dien = timKhoan(danhMuc, "DIEN");
  const nuoc = timKhoan(danhMuc, "NUOC");

  return (
    <div className="flex flex-col gap-8">
      {/* Nhóm 1: Phí quản lý */}
      {phiQuanLy && (
        <section aria-label="Phí quản lý" className="flex flex-col gap-4">
          <SectionHeader
            as="h2"
            eyebrow="Dịch vụ vận hành"
            title="Phí quản lý"
            description="Tính theo diện tích sử dụng (m²) của từng căn hộ hằng tháng."
            actions={laKeToan ? <LinkDoiGia khoan={phiQuanLy.khoan} tenKhoan={phiQuanLy.tenKhoan} /> : undefined}
          />
          <Card>
            <CardContent className="flex flex-col gap-4 pt-6">
              {phiQuanLy.dangApDung ? (
                <div className="flex flex-col gap-2">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-3">
                      <StatusBadge tone={toneTrangThaiBieuPhi(phiQuanLy.dangApDung.trangThai)}>
                        {phiQuanLy.dangApDung.trangThai}
                      </StatusBadge>
                      <span className="type-card-title font-semibold text-foreground">
                        {formatGiaKhoan(phiQuanLy.dangApDung.donGia, "PHI_QUAN_LY")}
                      </span>
                      <span className="type-ui text-muted-foreground">
                        Từ {formatThangNam(phiQuanLy.dangApDung.thangHieuLuc)}
                      </span>
                    </div>
                    <NutHuyPhienBan phienBan={phiQuanLy.dangApDung} laKeToan={laKeToan} onYeuCauHuy={onYeuCauHuy} />
                  </div>
                  {phiQuanLy.dangApDung.canCu && (
                    <p className="type-caption text-muted-foreground">Căn cứ: {phiQuanLy.dangApDung.canCu}</p>
                  )}
                </div>
              ) : (
                <ThongTinChuaCauHinh laKeToan={laKeToan} />
              )}

              <DanhSachSapApDung
                sapApDung={phiQuanLy.sapApDung}
                khoan="PHI_QUAN_LY"
                hienBangBac={false}
                laKeToan={laKeToan}
                onYeuCauHuy={onYeuCauHuy}
              />
            </CardContent>
          </Card>
        </section>
      )}

      {/* Nhóm 2: Phí gửi xe */}
      <section aria-label="Phí gửi xe" className="flex flex-col gap-4">
        <SectionHeader
          as="h2"
          eyebrow="Phương tiện"
          title="Phí gửi xe"
          description="Áp dụng theo từng loại phương tiện đăng ký tại căn hộ hằng tháng."
        />
        <Card>
          <CardContent className="pt-6">
            <div className="overflow-x-auto">
              <table className="w-full border-collapse text-left type-ui">
                <caption className="sr-only">Bảng biểu phí gửi xe theo bốn loại phương tiện</caption>
                <thead>
                  <tr className="border-b bg-muted text-foreground">
                    <th scope="col" className="px-3 py-2.5 font-medium">
                      Loại xe
                    </th>
                    <th scope="col" className="px-3 py-2.5 text-right font-medium">
                      Giá đang áp dụng
                    </th>
                    <th scope="col" className="px-3 py-2.5 font-medium">
                      Áp dụng &amp; Căn cứ
                    </th>
                    <th scope="col" className="px-3 py-2.5 font-medium">
                      Giá sắp áp dụng
                    </th>
                    {laKeToan && (
                      <th scope="col" className="px-3 py-2.5 text-right font-medium">
                        Thao tác
                      </th>
                    )}
                  </tr>
                </thead>
                <tbody>
                  {cacKhoanGuiXe.map((item) => {
                    const dang = item.dangApDung;
                    return (
                      <tr key={item.khoan} className="border-b align-top last:border-b-0">
                        <th scope="row" className="px-3 py-3 font-medium text-foreground">
                          {item.loaiPhuongTien ?? NHAN_KHOAN[item.khoan]}
                        </th>
                        <td className="px-3 py-3 text-right">
                          {dang ? (
                            <span className="font-semibold text-foreground">
                              {formatGiaKhoan(dang.donGia, item.khoan)}
                            </span>
                          ) : (
                            <span className="text-muted-foreground">Chưa cấu hình</span>
                          )}
                        </td>
                        <td className="px-3 py-3">
                          {dang ? (
                            <div className="flex flex-col gap-1">
                              <div className="flex flex-wrap items-center gap-2">
                                <StatusBadge tone={toneTrangThaiBieuPhi(dang.trangThai)}>{dang.trangThai}</StatusBadge>
                                <span>Từ {formatThangNam(dang.thangHieuLuc)}</span>
                              </div>
                              {dang.canCu && <p className="type-caption text-muted-foreground">Căn cứ: {dang.canCu}</p>}
                              <div className="pt-1">
                                <NutHuyPhienBan phienBan={dang} laKeToan={laKeToan} onYeuCauHuy={onYeuCauHuy} />
                              </div>
                            </div>
                          ) : laKeToan ? (
                            <Alert tone="warning">
                              <TriangleAlert aria-hidden="true" />
                              <AlertTitle>Khoản này chưa có giá, kỳ tính phí sẽ thiếu khoản này</AlertTitle>
                            </Alert>
                          ) : (
                            <span className="text-muted-foreground">—</span>
                          )}
                        </td>
                        <td className="px-3 py-3">
                          {item.sapApDung.length === 0 ? (
                            <span className="text-muted-foreground">—</span>
                          ) : (
                            <ul className="flex flex-col gap-2">
                              {item.sapApDung.map((sap) => (
                                <li key={sap.maBieuPhi} className="flex flex-col gap-1">
                                  <div className="flex flex-wrap items-center gap-2">
                                    <StatusBadge tone={toneTrangThaiBieuPhi(sap.trangThai)}>
                                      {sap.trangThai}
                                    </StatusBadge>
                                    <span className="font-medium">Từ {formatThangNam(sap.thangHieuLuc)}:</span>
                                    <span className="font-semibold">{formatGiaKhoan(sap.donGia, item.khoan)}</span>
                                  </div>
                                  {sap.canCu && (
                                    <p className="type-caption text-muted-foreground">Căn cứ: {sap.canCu}</p>
                                  )}
                                  <div>
                                    <NutHuyPhienBan phienBan={sap} laKeToan={laKeToan} onYeuCauHuy={onYeuCauHuy} />
                                  </div>
                                </li>
                              ))}
                            </ul>
                          )}
                        </td>
                        {laKeToan && (
                          <td className="px-3 py-3 text-right">
                            <LinkDoiGia khoan={item.khoan} tenKhoan={item.tenKhoan} />
                          </td>
                        )}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </CardContent>
        </Card>
      </section>

      {/* Nhóm 3: Điện và Nước */}
      <section aria-label="Điện và Nước sinh hoạt" className="flex flex-col gap-4">
        <SectionHeader
          as="h2"
          eyebrow="Tiêu thụ theo chỉ số"
          title="Điện và Nước sinh hoạt"
          description="Tính lũy tiến theo từng bậc tiêu thụ trong tháng của mỗi căn hộ."
        />
        <div className="grid gap-6 lg:grid-cols-2">
          {[dien, nuoc]
            .filter((item): item is KhoanBieuPhiResponse => Boolean(item))
            .map((item) => (
              <Card key={item.khoan}>
                <CardHeader className="flex flex-row items-start justify-between gap-3">
                  <div className="flex flex-col gap-1">
                    <CardTitle>{item.tenKhoan}</CardTitle>
                    <p className="type-caption text-muted-foreground">Đơn vị tính: {item.donViTinh}</p>
                  </div>
                  {laKeToan && <LinkDoiGia khoan={item.khoan} tenKhoan={item.tenKhoan} />}
                </CardHeader>
                <CardContent className="flex flex-col gap-4">
                  {item.dangApDung ? (
                    <div className="flex flex-col gap-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="flex flex-wrap items-center gap-2">
                          <StatusBadge tone={toneTrangThaiBieuPhi(item.dangApDung.trangThai)}>
                            {item.dangApDung.trangThai}
                          </StatusBadge>
                          <span className="type-ui font-medium">Từ {formatThangNam(item.dangApDung.thangHieuLuc)}</span>
                        </div>
                        <NutHuyPhienBan phienBan={item.dangApDung} laKeToan={laKeToan} onYeuCauHuy={onYeuCauHuy} />
                      </div>
                      <BangBacGia
                        khoan={item.khoan}
                        bacGia={item.dangApDung.bacGia}
                        caption={`Bảng bậc giá ${item.tenKhoan} đang áp dụng`}
                      />
                      {item.dangApDung.canCu && (
                        <p className="type-caption text-muted-foreground">Căn cứ: {item.dangApDung.canCu}</p>
                      )}
                    </div>
                  ) : (
                    <ThongTinChuaCauHinh laKeToan={laKeToan} />
                  )}

                  <DanhSachSapApDung
                    sapApDung={item.sapApDung}
                    khoan={item.khoan}
                    hienBangBac
                    laKeToan={laKeToan}
                    onYeuCauHuy={onYeuCauHuy}
                  />
                </CardContent>
              </Card>
            ))}
        </div>
      </section>
    </div>
  );
}
