package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.common.error.ApiException;

/** Dây chuyền tính lại mốc kỳ trước (spec 0019, AC-7, AC-9). */
class DayChuyenKyTruocTest {

	// covers: AC-9
	@Test
	void dungOBanGhiDaGhiNhanDauTien() {
		List<DayChuyenKyTruoc.ThayDoi> kq = DayChuyenKyTruoc
			.tinh(List.of(dong("2026-10", "Chờ xác minh ngoại lệ", "60", null, null),
					dong("2026-11", "Chưa ghi nhận/Đồng hồ lỗi", null, null, null),
					dong("2026-12", "Đã ghi nhận", "110", "10", null),
					dong("2027-01", "Đã ghi nhận", "120", "10", null)), new BigDecimal("40"));

		assertThat(kq).extracting(DayChuyenKyTruoc.ThayDoi::kyGhiChiSo)
			.containsExactly("2026-10", "2026-11", "2026-12");
		assertThat(kq).allSatisfy(t -> assertThat(t.chiSoKyTruocMoi()).isEqualByComparingTo("40"));
		assertThat(kq.get(0).luongMoi()).isNull();
		assertThat(kq.get(1).luongMoi()).isNull();
		assertThat(kq.get(2).luongCu()).isEqualByComparingTo("10");
		assertThat(kq.get(2).luongMoi()).isEqualByComparingTo("70");
	}

	// covers: AC-9
	@Test
	void khongCoBanGhiSauThiKhongDoiGi() {
		assertThat(DayChuyenKyTruoc.tinh(List.of(), BigDecimal.TEN)).isEmpty();
	}

	// covers: AC-9: không có bản ghi đã ghi nhận thì mọi bản ghi sau chỉ đổi mốc
	@Test
	void khongCoBanGhiDaGhiNhanThiDoiMocTatCa() {
		List<DayChuyenKyTruoc.ThayDoi> kq = DayChuyenKyTruoc
			.tinh(List.of(dong("2026-10", "Chờ xác minh ngoại lệ", "1", null, null),
					dong("2026-11", "Chưa ghi nhận/Đồng hồ lỗi", null, null, null)), new BigDecimal("40"));

		assertThat(kq).extracting(DayChuyenKyTruoc.ThayDoi::kyGhiChiSo).containsExactly("2026-10", "2026-11");
		assertThat(kq).allSatisfy(t -> {
			assertThat(t.chiSoKyTruocMoi()).isEqualByComparingTo("40");
			assertThat(t.luongMoi()).isNull();
		});
	}

	// covers: AC-7
	@Test
	void banGhiDaGhiNhanNhoHonSoDuyetThiChan() {
		assertThatThrownBy(() -> DayChuyenKyTruoc.tinh(List.of(dong("2026-10", "Đã ghi nhận", "120", "20", null)),
				new BigDecimal("150")))
			.isInstanceOf(ApiException.class)
			.hasMessage(
					"Bản ghi kỳ 10/2026 có chỉ số 120 nhỏ hơn số đang duyệt (150). Vui lòng xem lại trước khi duyệt.");
	}

	// covers: AC-9
	@Test
	void gapBanGhiDaDuyetLaLoiLapTrinh() {
		assertThatThrownBy(() -> DayChuyenKyTruoc.tinh(List.of(dong("2026-10", "Đã ghi nhận", "120", "20", "Đã duyệt")),
				BigDecimal.TEN))
			.isInstanceOf(IllegalStateException.class);
	}

	private static BanGhiChiSoDong dong(String ky, String trangThai, String chiSo, String luong, String ketQua) {
		return new BanGhiChiSoDong("BG00000001", "DH00000001", "KT00000001", ky, new BigDecimal("100"),
				(chiSo != null) ? new BigDecimal(chiSo) : null, (luong != null) ? new BigDecimal(luong) : null,
				trangThai, false, null, null, Instant.EPOCH, null, null, null, ketQua, null, null, null, null, null,
				null, null, null);
	}

}
