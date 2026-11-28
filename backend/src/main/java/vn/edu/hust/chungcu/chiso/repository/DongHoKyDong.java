package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Một đồng hồ của kỳ kèm bản ghi kỳ đó và số tổng hợp (spec 0020, AC-2, AC-3).
 *
 * @param banGhi {@code null} khi đồng hồ không có bản ghi kỳ này
 * @param chiSoGhiNhan số của bản ghi ghi nhận ở kỳ {@code R}, {@code null} khi không có
 * @param kyChoTruoc kỳ chờ nhỏ nhất trong khoảng {@code (R(M), M)}
 * @param kyChoSauGhiNhan kỳ chờ nhỏ nhất lớn hơn {@code R}
 */
public record DongHoKyDong(String maDongHo, String maCanHo, String loaiDongHo, String soSeri, BigDecimal chiSoBanDau,
		LocalDate ngayLapDat, LocalDate ngayNgung, BigDecimal chiSoCuoi, BanGhiKy banGhi, BigDecimal chiSoGhiNhan,
		String kyChoTruoc, String kyChoSauGhiNhan) {
}
