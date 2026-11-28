package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Tham số của hàng đợi xác minh (spec 0019, AC-5). */
class ThamSoHangDoiTest {

	private static final String CHO = "Chờ xác minh ngoại lệ";

	private static final String LOI = "Chưa ghi nhận/Đồng hồ lỗi";

	// covers: AC-5
	@Test
	void chuoiRongCoiNhuKhongGuiVaDungMacDinh() {
		ThamSoHangDoi kq = ThamSoHangDoi
			.tu(new BoLocHangDoiYeuCau(Arrays.asList("", "  "), " ", "", "  ", "", " ", "", "", ""));

		assertThat(kq.trangThaiGhi()).containsExactly(CHO);
		assertThat(kq.maToaNha()).isNull();
		assertThat(kq.loaiDongHo()).isNull();
		assertThat(kq.kyGhiChiSo()).isNull();
		assertThat(kq.conLoi()).isFalse();
		assertThat(kq.q()).isNull();
		assertThat(kq.trang().page()).isEqualTo(1);
		assertThat(kq.trang().size()).isEqualTo(20);
		assertThat(kq.trang().sortField()).isEqualTo("kyGhiChiSo");
		assertThat(kq.trang().dir()).isEqualTo(Sort.Direction.ASC);
	}

	// covers: AC-5
	@Test
	void gopTrangThaiLapVaChuanHoaThamSo() {
		ThamSoHangDoi kq = ThamSoHangDoi.tu(new BoLocHangDoiYeuCau(List.of(LOI, " " + LOI, CHO), " a ", "Điện",
				"2026-12", "true", " dh0001 ", null, null, "noiLap,desc"));

		assertThat(kq.trangThaiGhi()).containsExactly(LOI, CHO);
		assertThat(kq.maToaNha()).isEqualTo("A");
		assertThat(kq.loaiDongHo()).isEqualTo("Điện");
		assertThat(kq.kyGhiChiSo()).isEqualTo("2026-12");
		assertThat(kq.conLoi()).isTrue();
		assertThat(kq.q()).isEqualTo("dh0001");
		assertThat(kq.trang().sortField()).isEqualTo("noiLap");
		assertThat(kq.trang().dir()).isEqualTo(Sort.Direction.DESC);
	}

	// covers: AC-5: bản ghi đã ghi nhận không thuộc hàng đợi
	@Test
	void trangThaiDaGhiNhanBiTuChoi() {
		assertThat(loi(boLoc(List.of("Đã ghi nhận"), null, null, null))).extracting(FieldError::field)
			.containsExactly("trangThaiGhi");
	}

	// covers: AC-5
	@Test
	void kyThangKhongCoThatVaConLoiKhacTrueFalseBiTuChoi() {
		assertThat(loi(boLoc(null, "2026-13", "TRUE", null))).extracting(FieldError::field)
			.containsExactly("kyGhiChiSo", "conLoi");
	}

	// covers: AC-5
	@Test
	void tuKhoaToiDa100CodePoint() {
		String dung = "😀".repeat(100);
		assertThat(ThamSoHangDoi.tu(boLoc(null, null, null, dung)).q()).isEqualTo(dung);

		assertThat(loi(boLoc(null, null, null, dung + "a")))
			.containsExactly(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
	}

	private static BoLocHangDoiYeuCau boLoc(List<String> trangThai, String ky, String conLoi, String q) {
		return new BoLocHangDoiYeuCau(trangThai, null, null, ky, conLoi, q, null, null, null);
	}

	private static List<FieldError> loi(BoLocHangDoiYeuCau yeuCau) {
		return catchThrowableOfType(ApiException.class, () -> ThamSoHangDoi.tu(yeuCau)).getErrors();
	}

}
