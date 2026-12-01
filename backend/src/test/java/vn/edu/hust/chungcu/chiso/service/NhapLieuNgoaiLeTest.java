package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.DecimalNode;
import tools.jackson.databind.node.IntNode;
import tools.jackson.databind.node.StringNode;
import vn.edu.hust.chungcu.chiso.dto.BaoSuCoRequest;
import vn.edu.hust.chungcu.chiso.dto.XacMinhNgoaiLeRequest;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Kiểm body báo sự cố và xác minh (spec 0019, AC-3, AC-6). */
class NhapLieuNgoaiLeTest {

	private static final String KHONG_DUNG = "Trường này không dùng cho kết quả đã chọn";

	private static final String MIEN_CHI_SO = "Chỉ số phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân";

	private static final String MIEN_QUAY_VONG = "Giá trị quay vòng phải lớn hơn 0, tối đa 10000000000 "
			+ "và tối đa 2 chữ số thập phân";

	// covers: AC-3
	@Test
	void baoSuCoChuanHoaNfcCatHaiDauVaVietHoaMaDongHo() {
		String nfd = Normalizer.normalize("Đứt niêm phong", Normalizer.Form.NFD);

		NhapLieuNgoaiLe.BaoSuCo kq = NhapLieuNgoaiLe.baoSuCo(new BaoSuCoRequest(chu(" dh00000001 "), chu("2026-11"),
				chu("  " + nfd + " "), chu("  Niêm phong bị cắt  "), so("12.5"), null));

		assertThat(kq.maDongHo()).isEqualTo("DH00000001");
		assertThat(kq.loaiSuCo()).isEqualTo("Đứt niêm phong");
		assertThat(kq.ghiChu()).isEqualTo("Niêm phong bị cắt");
		assertThat(kq.chiSoHienTai()).isEqualByComparingTo("12.5");
	}

	// covers: AC-3
	@Test
	void ghiChuSuCoGioiHan500CodePointChuKhongPhaiKyTuUtf16() {
		String dung = "😀".repeat(500);
		assertThat(NhapLieuNgoaiLe.baoSuCo(suCo("Đồng hồ hỏng", dung, null)).ghiChu()).isEqualTo(dung);

		assertThat(loi(() -> NhapLieuNgoaiLe.baoSuCo(suCo("Đồng hồ hỏng", "😀".repeat(501), null))))
			.containsExactly(new FieldError("ghiChu", "Tối đa 500 ký tự"));
	}

	// covers: AC-3
	@Test
	void loaiSuCoSaiKieuJsonBaoGiaTriKhongHopLe() {
		assertThat(loi(() -> NhapLieuNgoaiLe
			.baoSuCo(new BaoSuCoRequest(chu("DH00000001"), chu("2026-11"), IntNode.valueOf(5), chu("x"), null, null))))
			.containsExactly(new FieldError("loaiSuCo", "Giá trị không hợp lệ"));
	}

	// covers: AC-3
	@Test
	void loaiSuCoSaiThiChiSoChiKiemMienGiaTri() {
		FieldError loaiSai = new FieldError("loaiSuCo", "Loại sự cố không hợp lệ");

		assertThat(loi(() -> NhapLieuNgoaiLe.baoSuCo(suCo("Mất", "x", so("5"))))).containsExactly(loaiSai);
		assertThat(loi(() -> NhapLieuNgoaiLe.baoSuCo(suCo("Mất", "x", so("-1"))))).containsExactly(loaiSai,
				new FieldError("chiSoHienTai", MIEN_CHI_SO));
	}

	// covers: AC-3
	@Test
	void khongTiepCanDuocCungKhongDuocGuiChiSo() {
		assertThat(loi(() -> NhapLieuNgoaiLe.baoSuCo(suCo("Không tiếp cận được", "x", so("0")))))
			.containsExactly(new FieldError("chiSoHienTai", "Chỉ nhập chỉ số khi đồng hồ đứt niêm phong"));
	}

	// covers: AC-6
	@Test
	void tuChoiKemTruongSoSaiMienVanBaoTruongKhongDung() {
		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than("TU_CHOI", null, so("0"), null, "x"))))
			.containsExactly(new FieldError("giaTriQuayVong", KHONG_DUNG));
	}

	// covers: AC-6
	@Test
	void tuChoiNhanLoaiNgoaiLeRongNhuKhongGui() {
		NhapLieuNgoaiLe.XacMinh kq = NhapLieuNgoaiLe.xacMinh(than("TU_CHOI", chu("  "), null, null, " Mờ số "));

		assertThat(kq.duyet()).isFalse();
		assertThat(kq.loaiNgoaiLe()).isNull();
		assertThat(kq.ghiChu()).isEqualTo("Mờ số");
	}

	// covers: AC-6
	@Test
	void duyetThieuHoacSaiLoaiThiKhongDoiTruongSo() {
		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than("DUYET", chu(" "), null, null, "x"))))
			.containsExactly(new FieldError("loaiNgoaiLe", "Vui lòng chọn loại ngoại lệ"));
		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than("DUYET", chu("Khác"), so("-5"), null, "x")))).containsExactly(
				new FieldError("loaiNgoaiLe", "Loại ngoại lệ không hợp lệ"),
				new FieldError("giaTriQuayVong", MIEN_QUAY_VONG));
	}

	// covers: AC-6
	@Test
	void thieuKetQuaThiKhongDoiTruongSoCuaLoaiDaChon() {
		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than(null, chu("Điều chỉnh"), null, null, "x"))))
			.containsExactly(new FieldError("ketQua", "Vui lòng chọn kết quả xác minh"));
	}

	// covers: AC-6
	@Test
	void giaTriQuayVongNhanDungBienTren() {
		assertThat(NhapLieuNgoaiLe.xacMinh(quayVong("10000000000")).dauVao().giaTriQuayVong())
			.isEqualByComparingTo("10000000000");

		for (String sai : List.of("0", "10000000000.01", "100.001")) {
			assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(quayVong(sai)))).as(sai)
				.containsExactly(new FieldError("giaTriQuayVong", MIEN_QUAY_VONG));
		}
	}

	// covers: AC-6
	@Test
	void luongDieuChinhNhanSoKhongVaTuChoiSoAm() {
		assertThat(
				NhapLieuNgoaiLe.xacMinh(than("DUYET", chu("Điều chỉnh"), null, so("0"), "x")).dauVao().luongTieuThu())
			.isEqualByComparingTo("0");

		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than("DUYET", chu("Điều chỉnh"), null, so("-0.01"), "x"))))
			.containsExactly(new FieldError("luongTieuThu",
					"Lượng tiêu thụ phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân"));
	}

	// covers: AC-6
	@Test
	void ghiChuXacMinhBatBuocVaToiDa500KyTu() {
		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than("TU_CHOI", null, null, null, "   "))))
			.containsExactly(new FieldError("ghiChuXacMinh", "Vui lòng nhập ghi chú xác minh"));
		assertThat(loi(() -> NhapLieuNgoaiLe.xacMinh(than("TU_CHOI", null, null, null, "a".repeat(501)))))
			.containsExactly(new FieldError("ghiChuXacMinh", "Tối đa 500 ký tự"));
	}

	private static List<FieldError> loi(ThrowingCallable goi) {
		return catchThrowableOfType(ApiException.class, goi).getErrors();
	}

	private static BaoSuCoRequest suCo(String loai, String ghiChu, JsonNode chiSo) {
		return new BaoSuCoRequest(chu("DH00000001"), chu("2026-11"), chu(loai), chu(ghiChu), chiSo, null);
	}

	private static XacMinhNgoaiLeRequest than(String ketQua, JsonNode loai, JsonNode quayVong, JsonNode luong,
			String ghiChu) {
		return new XacMinhNgoaiLeRequest((ketQua != null) ? chu(ketQua) : null, loai, quayVong, null, null, luong,
				chu(ghiChu));
	}

	private static XacMinhNgoaiLeRequest quayVong(String giaTri) {
		return than("DUYET", chu("Quay vòng số"), so(giaTri), null, "x");
	}

	private static JsonNode chu(String value) {
		return StringNode.valueOf(value);
	}

	private static JsonNode so(String value) {
		return DecimalNode.valueOf(new BigDecimal(value));
	}

}
