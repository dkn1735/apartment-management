package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.text.Normalizer;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

class ThamSoTongHopTest {

	private static final YearMonth NAY = YearMonth.of(2026, 11);

	// AC-5
	@Test
	void macDinh() {
		ThamSoTongHop thamSo = ThamSoTongHop.danhSach(loc("2026-11", " ", "", null, "", " "), NAY);
		assertThat(thamSo.ky()).isEqualTo(NAY);
		assertThat(thamSo.maToaNha()).isNull();
		assertThat(thamSo.loaiDongHo()).isNull();
		assertThat(thamSo.tinhTrang()).isEmpty();
		assertThat(thamSo.coTheTinhLai()).isNull();
		assertThat(thamSo.q()).isNull();
		assertThat(thamSo.trang().page()).isEqualTo(1);
		assertThat(thamSo.trang().size()).isEqualTo(20);
		assertThat(thamSo.trang().sortField()).isEqualTo("maCanHo");
		assertThat(thamSo.trang().dir()).isEqualTo(Sort.Direction.ASC);
	}

	// AC-5: NFC, cắt hai đầu, viết hoa tòa, gộp giá trị lặp, sort vắng chiều
	@Test
	void chuanHoa() {
		String nfd = Normalizer.normalize("Đủ số", Normalizer.Form.NFD);
		ThamSoTongHop thamSo = ThamSoTongHop
			.danhSach(new BoLocTongHopYeuCau(" 2026-10 ", " a ", Normalizer.normalize("Nước", Normalizer.Form.NFD),
					List.of(nfd, "Đủ số", "", "Chưa ghi"), "false", " 01 ", " 2 ", "5", " luongTieuThu "), NAY);
		assertThat(thamSo.ky()).isEqualTo(YearMonth.of(2026, 10));
		assertThat(thamSo.maToaNha()).isEqualTo("A");
		assertThat(thamSo.loaiDongHo()).isEqualTo("Nước");
		assertThat(thamSo.tinhTrang()).containsExactlyInAnyOrder("Đủ số", "Chưa ghi");
		assertThat(thamSo.coTheTinhLai()).isFalse();
		assertThat(thamSo.q()).isEqualTo("01");
		assertThat(thamSo.trang().page()).isEqualTo(2);
		assertThat(thamSo.trang().size()).isEqualTo(5);
		assertThat(thamSo.trang().sortField()).isEqualTo("luongTieuThu");
		assertThat(thamSo.trang().dir()).isEqualTo(Sort.Direction.ASC);
	}

	// AC-5: mọi lỗi gộp vào một 400
	@Test
	void gopMoiLoi() {
		assertThatThrownBy(() -> ThamSoTongHop.danhSach(new BoLocTongHopYeuCau("", "KHONGCO", "Gas",
				List.of("Đủ số", "Hợp lệ"), "1", "x".repeat(101), "0", "101", "createdAt,desc"), NAY))
			.isInstanceOfSatisfying(ApiException.class, ex -> {
				assertThat(ex.getErrors()).extracting(FieldError::field)
					.containsExactly("kyGhiChiSo", "loaiDongHo", "tinhTrang", "coTheTinhLai", "q", "page", "size",
							"sort");
				assertThat(ex.getErrors().get(0).message()).isEqualTo("Vui lòng chọn kỳ");
			});
	}

	// AC-5
	@Test
	void kySai() {
		kyLoi("2026-13", "Kỳ không hợp lệ");
		kyLoi("11/2026", "Kỳ không hợp lệ");
		kyLoi("2026-12", "Kỳ không được sau kỳ hiện tại");
		kyLoi(null, "Vui lòng chọn kỳ");
	}

	// AC-6: tóm tắt vắng kỳ thì lấy kỳ liền trước, cùng luật kiểm
	@Test
	void tomTat() {
		assertThat(ThamSoTongHop.tomTat(null, null, NAY).ky()).isEqualTo(YearMonth.of(2026, 10));
		assertThat(ThamSoTongHop.tomTat(" ", "b", YearMonth.of(2026, 1)).ky()).isEqualTo(YearMonth.of(2025, 12));
		assertThat(ThamSoTongHop.tomTat("2026-11", "b", NAY).maToaNha()).isEqualTo("B");
		assertThatThrownBy(() -> ThamSoTongHop.tomTat("2026-12", null, NAY)).isInstanceOf(ApiException.class);
		assertThatThrownBy(() -> ThamSoTongHop.tomTat("abc", null, NAY)).isInstanceOf(ApiException.class);
	}

	private static void kyLoi(String ky, String cau) {
		assertThatThrownBy(() -> ThamSoTongHop.danhSach(loc(ky, null, null, null, null, null), NAY))
			.isInstanceOfSatisfying(ApiException.class,
					ex -> assertThat(ex.getErrors()).extracting(FieldError::message).containsExactly(cau));
	}

	private static BoLocTongHopYeuCau loc(String ky, String toa, String loai, List<String> tinhTrang, String coThe,
			String q) {
		return new BoLocTongHopYeuCau(ky, toa, loai, tinhTrang, coThe, q, null, null, null);
	}

}
