package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Kiểm tra lọc và phân trang danh sách đồng hồ (spec 0017, AC-3). */
class ThamSoDanhSachTest {

	@Test
	void macDinhVaChuanHoaThamSo() {
		ThamSoDanhSach kq = ThamSoDanhSach
			.tu(new BoLocYeuCau(" a ", "", "  ", List.of(" ", ""), List.of("Chưa ghi", " "), "  ", null, null, null));
		assertThat(kq.maToaNha()).isEqualTo("A");
		assertThat(kq.loaiDongHo()).isNull();
		assertThat(kq.noiLap()).isNull();
		assertThat(kq.trangThaiDongHo()).containsExactly("Đang hoạt động");
		assertThat(kq.trangThaiGhi()).containsExactly("");
		assertThat(kq.q()).isNull();
		assertThat(kq.trang().page()).isEqualTo(1);
		assertThat(kq.trang().size()).isEqualTo(20);
	}

	@Test
	void tuKhoa100CodePointHopLeVa101BiTuChoi() {
		String dung = "😀".repeat(100);
		assertThat(ThamSoDanhSach.tu(new BoLocYeuCau(null, null, null, null, null, dung, null, null, null)).q())
			.isEqualTo(dung);

		String qua = "😀".repeat(101);
		assertThatThrownBy(
				() -> ThamSoDanhSach.tu(new BoLocYeuCau(null, null, null, null, null, qua, null, null, null)))
			.isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(List.of("q"));
	}

	@Test
	void gopLoiNhieuThamSoTrongMot400() {
		BoLocYeuCau sai = new BoLocYeuCau(null, "Gas", "KHU", List.of("Đang hoạt động", "X"), List.of("Khác"),
				"a".repeat(101), "0", "101", "maDongHo,side");
		assertThatThrownBy(() -> ThamSoDanhSach.tu(sai)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(List.of("loaiDongHo", "noiLap", "trangThaiDongHo", "tinhTrangKy", "q", "page", "size", "sort"));
	}

}
