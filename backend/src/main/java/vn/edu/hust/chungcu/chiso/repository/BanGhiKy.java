package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;

/** Bản ghi kỳ đang tổng hợp của một đồng hồ (spec 0020, Data model sketch). */
public record BanGhiKy(String maBanGhi, String trangThaiGhi, BigDecimal chiSoKyTruoc, BigDecimal chiSoHienTai,
		BigDecimal luongTieuThu, boolean tangBatThuong, boolean daSua, String loaiNgoaiLe, String ketQuaXacMinh,
		String ghiChuXacMinh, String loaiSuCo) {
}
