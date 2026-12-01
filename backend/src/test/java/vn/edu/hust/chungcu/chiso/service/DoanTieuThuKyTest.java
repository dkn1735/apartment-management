package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;
import vn.edu.hust.chungcu.chiso.repository.BanGhiKy;
import vn.edu.hust.chungcu.chiso.repository.DongHoKyDong;

class DoanTieuThuKyTest {

	private static final YearMonth KY = YearMonth.of(2026, 9);

	// AC-2
	@Test
	void banGhiDaGhiNhanLaDoanHopLe() {
		DoanTieuThu doan = mot(dongHo(null, null, banGhi("Đã ghi nhận", "100", "130", "30"), null, null, null));
		assertThat(doan.nguon()).isEqualTo("BAN_GHI");
		assertThat(doan.tinhTrang()).isEqualTo("Hợp lệ");
		assertThat(doan.maBanGhi()).isEqualTo("BG00000001");
		assertThat(doan.chiSoDau()).isEqualByComparingTo("100");
		assertThat(doan.chiSoCuoi()).isEqualByComparingTo("130");
		assertThat(doan.luongTieuThu()).isEqualByComparingTo("30");
		assertThat(doan.kyChoTinhLai()).isNull();
	}

	// AC-2
	@Test
	void banGhiChuaGhiNhanKhongCoLuong() {
		DoanTieuThu cho = mot(
				dongHo(null, null, banGhi("Chờ xác minh ngoại lệ", "100", "95", null), null, "2026-08", null));
		assertThat(cho.tinhTrang()).isEqualTo("Chờ xác minh");
		assertThat(cho.chiSoCuoi()).isEqualByComparingTo("95");
		assertThat(cho.luongTieuThu()).isNull();
		assertThat(cho.kyChoTinhLai()).isNull();
		DoanTieuThu loi = mot(
				dongHo(null, null, banGhi("Chưa ghi nhận/Đồng hồ lỗi", "100", null, null), null, null, null));
		assertThat(loi.tinhTrang()).isEqualTo("Không ghi được");
		assertThat(loi.chiSoCuoi()).isNull();
		assertThat(loi.luongTieuThu()).isNull();
	}

	// AC-2: còn chạy tới cuối kỳ mà thiếu bản ghi là chưa ghi, kể cả khi ngừng sau đó
	@Test
	void conChayToiCuoiKyMaThieuBanGhiLaChuaGhi() {
		for (LocalDate ngayNgung : new LocalDate[] { null, LocalDate.of(2026, 10, 1) }) {
			DoanTieuThu doan = mot(dongHo(ngayNgung, null, null, null, null, null));
			assertThat(doan.tinhTrang()).isEqualTo("Chưa ghi");
			assertThat(doan.maBanGhi()).isNull();
			assertThat(doan.chiSoDau()).isNull();
			assertThat(doan.chiSoCuoi()).isNull();
			assertThat(doan.luongTieuThu()).isNull();
			assertThat(doan.tangBatThuong()).isFalse();
		}
	}

	// AC-2: ngừng ngày cuối kỳ vẫn là ngừng trong kỳ
	@Test
	void ngungTrongKyKhongCoBanGhiChiCoDoanNgung() {
		DoanTieuThu doan = mot(dongHo(LocalDate.of(2026, 9, 30), "155.5", null, "120", null, null));
		assertThat(doan.nguon()).isEqualTo("DOAN_NGUNG");
		assertThat(doan.tinhTrang()).isEqualTo("Hợp lệ");
		assertThat(doan.ngayNgung()).isEqualTo(LocalDate.of(2026, 9, 30));
		assertThat(doan.chiSoDau()).isEqualByComparingTo("120");
		assertThat(doan.chiSoCuoi()).isEqualByComparingTo("155.5");
		assertThat(doan.luongTieuThu()).isEqualByComparingTo("35.5");
		assertThat(doan.maBanGhi()).isNull();
	}

	// AC-2: chưa có bản ghi ghi nhận nào thì tính từ chỉ số ban đầu
	@Test
	void doanNgungDungChiSoBanDauKhiChuaGhiNhan() {
		DoanTieuThu doan = mot(dongHo(LocalDate.of(2026, 9, 1), "60", null, null, null, null));
		assertThat(doan.chiSoDau()).isEqualByComparingTo("50");
		assertThat(doan.luongTieuThu()).isEqualByComparingTo("10");
	}

	// AC-2
	@Test
	void doanNgungKhongDocDuocHoacDangCho() {
		DoanTieuThu khongDoc = mot(dongHo(LocalDate.of(2026, 9, 15), null, null, null, null, "2026-08"));
		assertThat(khongDoc.tinhTrang()).isEqualTo("Không đọc được");
		assertThat(khongDoc.luongTieuThu()).isNull();
		assertThat(khongDoc.kyChoTinhLai()).isNull();
		DoanTieuThu cho = mot(dongHo(LocalDate.of(2026, 9, 15), "60", null, null, null, "2026-08"));
		assertThat(cho.tinhTrang()).isEqualTo("Chờ xác minh");
		assertThat(cho.chiSoCuoi()).isEqualByComparingTo("60");
		assertThat(cho.luongTieuThu()).isNull();
		assertThat(cho.kyChoTinhLai()).isEqualTo("2026-08");
	}

	// AC-2: bản ghi đứng trước đoạn ngừng
	@Test
	void ngungTrongKyCoBanGhiThiHaiDoan() {
		List<DoanTieuThu> doan = DoanTieuThuKy.cua(
				dongHo(LocalDate.of(2026, 9, 15), "140", banGhi("Đã ghi nhận", "100", "130", "30"), "130", null, null),
				KY);
		assertThat(doan).extracting(DoanTieuThu::nguon).containsExactly("BAN_GHI", "DOAN_NGUNG");
		assertThat(doan.get(1).luongTieuThu()).isEqualByComparingTo("10");
	}

	// AC-3
	@Test
	void nhanLayTuBanGhi() {
		BanGhiKy duyet = new BanGhiKy("BG00000001", "Đã ghi nhận", so("100"), so("130"), so("30"), true, true,
				"Quay vòng số", "Đã duyệt", "Đã kiểm tra", "Đứt niêm phong");
		DoanTieuThu doan = mot(dongHo(null, null, duyet, null, "2026-07", null));
		assertThat(doan.tangBatThuong()).isTrue();
		assertThat(doan.daSua()).isTrue();
		assertThat(doan.biTuChoi()).isFalse();
		assertThat(doan.loaiNgoaiLe()).isEqualTo("Quay vòng số");
		assertThat(doan.loaiSuCo()).isEqualTo("Đứt niêm phong");
		// Ghi chú xác minh chỉ trả khi bị từ chối
		assertThat(doan.ghiChuXacMinh()).isNull();
		assertThat(doan.kyChoTinhLai()).isEqualTo("2026-07");

		BanGhiKy tuChoi = new BanGhiKy("BG00000002", "Chưa ghi nhận/Đồng hồ lỗi", so("100"), so("90"), null, false,
				false, null, "Từ chối", "Chụp lại số", null);
		DoanTieuThu biTuChoi = mot(dongHo(null, null, tuChoi, null, null, null));
		assertThat(biTuChoi.biTuChoi()).isTrue();
		assertThat(biTuChoi.ghiChuXacMinh()).isEqualTo("Chụp lại số");
		assertThat(biTuChoi.chiSoCuoi()).isEqualByComparingTo("90");
	}

	private static DoanTieuThu mot(DongHoKyDong dongHo) {
		List<DoanTieuThu> doan = DoanTieuThuKy.cua(dongHo, KY);
		assertThat(doan).hasSize(1);
		return doan.get(0);
	}

	private static DongHoKyDong dongHo(LocalDate ngayNgung, String chiSoCuoi, BanGhiKy banGhi, String chiSoGhiNhan,
			String kyChoTruoc, String kyChoSau) {
		return new DongHoKyDong("DH00000001", "A-0101", "Điện", null, so("50"), LocalDate.of(2026, 1, 5), ngayNgung,
				so(chiSoCuoi), banGhi, so(chiSoGhiNhan), kyChoTruoc, kyChoSau);
	}

	private static BanGhiKy banGhi(String trangThai, String kyTruoc, String hienTai, String luong) {
		return new BanGhiKy("BG00000001", trangThai, so(kyTruoc), so(hienTai), so(luong), false, false, null, null,
				null, null);
	}

	private static BigDecimal so(String value) {
		return (value != null) ? new BigDecimal(value) : null;
	}

}
