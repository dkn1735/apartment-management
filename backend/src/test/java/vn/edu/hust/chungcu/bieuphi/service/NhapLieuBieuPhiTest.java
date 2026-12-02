package vn.edu.hust.chungcu.bieuphi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.YearMonth;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Đọc và kiểm dữ liệu nhập của biểu phí (spec 0023, AC-6, AC-8). */
class NhapLieuBieuPhiTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final YearMonth HIEN_TAI = YearMonth.of(2026, 12);

	private static List<FieldError> loi(String json) {
		return loiCua(() -> NhapLieuBieuPhi.banHanh(JSON.readTree(json), HIEN_TAI));
	}

	private static List<FieldError> loiCua(Runnable viec) {
		try {
			viec.run();
		}
		catch (ApiException ex) {
			assertThat(ex.getStatus().value()).isEqualTo(400);
			return ex.getErrors();
		}
		throw new AssertionError("Không ném 400");
	}

	private static Arguments ca(String ten, String json, String truong, String cau) {
		return Arguments.of(ten, json, truong, cau);
	}

	static Stream<Arguments> donGiaSai() {
		String dau = "{\"khoan\":\"GUI_XE_MAY\",\"thangHieuLuc\":\"2027-01\",";
		return Stream.of(ca("vắng", dau + "\"x\":1}", "donGia", "Vui lòng nhập đơn giá"),
				ca("null", dau + "\"donGia\":null}", "donGia", "Vui lòng nhập đơn giá"),
				ca("chuỗi", dau + "\"donGia\":\"8000\"}", "donGia", "Đơn giá phải là số nguyên đồng"),
				ca("số lẻ", dau + "\"donGia\":5.5}", "donGia", "Đơn giá phải là số nguyên đồng"),
				ca("5.0", dau + "\"donGia\":5.0}", "donGia", "Đơn giá phải là số nguyên đồng"),
				ca("1e3", dau + "\"donGia\":1e3}", "donGia", "Đơn giá phải là số nguyên đồng"),
				ca("1e400", dau + "\"donGia\":1e400}", "donGia", "Đơn giá phải là số nguyên đồng"),
				ca("boolean", dau + "\"donGia\":true}", "donGia", "Đơn giá phải là số nguyên đồng"),
				ca("âm", dau + "\"donGia\":-1}", "donGia", "Đơn giá từ 0 đến 10.000.000 đồng"),
				ca("quá trần", dau + "\"donGia\":10000001}", "donGia", "Đơn giá từ 0 đến 10.000.000 đồng"),
				ca("số cực lớn", dau + "\"donGia\":99999999999999999999999}", "donGia",
						"Đơn giá từ 0 đến 10.000.000 đồng"),
				ca("có bậc giá", dau + "\"donGia\":1,\"bacGia\":[]}", "bacGia", "Khoản phí này không dùng bậc giá"));
	}

	@ParameterizedTest(name = "đơn giá {0}")
	@MethodSource("donGiaSai")
	void donGiaSaiRaDungCau(String ten, String json, String truong, String cau) {
		assertThat(loi(json)).containsExactly(new FieldError(truong, cau));
	}

	static Stream<Arguments> khoanVaThangSai() {
		return Stream.of(
				ca("khoản vắng", "{\"thangHieuLuc\":\"2027-01\",\"donGia\":1}", "khoan", "Vui lòng chọn khoản phí"),
				ca("khoản rỗng", "{\"khoan\":\"  \",\"thangHieuLuc\":\"2027-01\"}", "khoan", "Vui lòng chọn khoản phí"),
				ca("khoản là số", "{\"khoan\":1,\"thangHieuLuc\":\"2027-01\"}", "khoan", "Khoản phí không hợp lệ"),
				ca("khoản lạ", "{\"khoan\":\"XE_TAI\",\"thangHieuLuc\":\"2027-01\"}", "khoan",
						"Khoản phí không hợp lệ"),
				ca("tháng vắng", "{\"khoan\":\"PHI_QUAN_LY\",\"donGia\":1}", "thangHieuLuc",
						"Vui lòng chọn tháng bắt đầu hiệu lực"),
				ca("tháng sai mẫu", "{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2027-13\",\"donGia\":1}",
						"thangHieuLuc", "Tháng hiệu lực không hợp lệ"),
				ca("tháng không phải chuỗi", "{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":202701,\"donGia\":1}",
						"thangHieuLuc", "Tháng hiệu lực không hợp lệ"),
				ca("quá 24 tháng", "{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2029-01\",\"donGia\":1}",
						"thangHieuLuc", "Chỉ ban hành trước tối đa 24 tháng"),
				ca("căn cứ không phải chuỗi",
						"{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2027-01\",\"donGia\":1,\"canCu\":5}", "canCu",
						"Căn cứ không hợp lệ"),
				ca("căn cứ 501 ký tự",
						"{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2027-01\",\"donGia\":1,\"canCu\":\""
								+ "a".repeat(501) + "\"}",
						"canCu", "Căn cứ tối đa 500 ký tự"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("khoanVaThangSai")
	void khoanThangVaCanCuSaiRaDungCau(String ten, String json, String truong, String cau) {
		assertThat(loi(json)).extracting(FieldError::field, FieldError::message)
			.contains(org.assertj.core.groups.Tuple.tuple(truong, cau));
	}

	@Test
	void khoanSaiThiBoQuaDonGiaVaBacGia() {
		assertThat(loi("{\"khoan\":\"XE_TAI\",\"thangHieuLuc\":\"2027-01\",\"donGia\":\"x\",\"bacGia\":5}"))
			.extracting(FieldError::field)
			.containsExactly("khoan");
	}

	@Test
	void mucLoiTheoThuTuKhoanThangDonGiaBacGiaCanCu() {
		assertThat(loi("{\"khoan\":\"\",\"thangHieuLuc\":\"\",\"canCu\":1}")).extracting(FieldError::field)
			.containsExactly("khoan", "thangHieuLuc", "canCu");
		assertThat(loi("{\"khoan\":\"DIEN\",\"thangHieuLuc\":\"x\",\"donGia\":1,\"bacGia\":[],\"canCu\":1}"))
			.extracting(FieldError::field)
			.containsExactly("thangHieuLuc", "donGia", "bacGia", "canCu");
	}

	static Stream<Arguments> bacSai() {
		String dau = "{\"khoan\":\"DIEN\",\"thangHieuLuc\":\"2027-01\",\"bacGia\":";
		return Stream.of(
				ca("vắng", "{\"khoan\":\"DIEN\",\"thangHieuLuc\":\"2027-01\"}", "bacGia",
						"Vui lòng nhập ít nhất một bậc giá"),
				ca("null", dau + "null}", "bacGia", "Vui lòng nhập ít nhất một bậc giá"),
				ca("mảng rỗng", dau + "[]}", "bacGia", "Vui lòng nhập ít nhất một bậc giá"),
				ca("không phải mảng", dau + "{}}", "bacGia", "Bậc giá không hợp lệ"),
				ca("11 bậc", dau + "[" + "{\"denMuc\":1,\"donGia\":1},".repeat(10) + "{\"donGia\":1}]}", "bacGia",
						"Tối đa 10 bậc giá"),
				ca("phần tử không phải object", dau + "[5]}", "bacGia[0]", "Bậc giá không hợp lệ"),
				ca("thiếu ngưỡng bậc giữa", dau + "[{\"donGia\":1},{\"donGia\":2}]}", "bacGia[0].denMuc",
						"Vui lòng nhập ngưỡng trên của bậc"),
				ca("ngưỡng lẻ", dau + "[{\"denMuc\":5.5,\"donGia\":1},{\"donGia\":2}]}", "bacGia[0].denMuc",
						"Ngưỡng phải là số nguyên từ 1 đến 100.000"),
				ca("ngưỡng 0", dau + "[{\"denMuc\":0,\"donGia\":1},{\"donGia\":2}]}", "bacGia[0].denMuc",
						"Ngưỡng phải là số nguyên từ 1 đến 100.000"),
				ca("ngưỡng quá trần", dau + "[{\"denMuc\":100001,\"donGia\":1},{\"donGia\":2}]}", "bacGia[0].denMuc",
						"Ngưỡng phải là số nguyên từ 1 đến 100.000"),
				ca("ngưỡng không tăng",
						dau + "[{\"denMuc\":50,\"donGia\":1},{\"denMuc\":50,\"donGia\":2},{\"donGia\":3}]}",
						"bacGia[1].denMuc", "Ngưỡng phải lớn hơn ngưỡng của bậc trước"),
				ca("bậc cuối có ngưỡng", dau + "[{\"denMuc\":50,\"donGia\":1},{\"denMuc\":60,\"donGia\":2}]}",
						"bacGia[1].denMuc", "Bậc cuối không có ngưỡng trên"),
				ca("giá bậc âm", dau + "[{\"denMuc\":50,\"donGia\":-1},{\"donGia\":2}]}", "bacGia[0].donGia",
						"Đơn giá từ 0 đến 10.000.000 đồng"),
				ca("giá bậc vắng", dau + "[{\"donGia\":null}]}", "bacGia[0].donGia", "Vui lòng nhập đơn giá"),
				ca("điện có donGia", "{\"khoan\":\"NUOC\",\"thangHieuLuc\":\"2027-01\",\"donGia\":1,"
						+ "\"bacGia\":[{\"donGia\":1}]}", "donGia", "Điện, nước nhập giá theo bậc"));
	}

	@ParameterizedTest(name = "bậc giá {0}")
	@MethodSource("bacSai")
	void bacGiaSaiRaDungCau(String ten, String json, String truong, String cau) {
		assertThat(loi(json)).containsExactly(new FieldError(truong, cau));
	}

	@Test
	void loiTrongBacTheoThuTuChiSoRoiDenMucTruocDonGia() {
		assertThat(loi("{\"khoan\":\"DIEN\",\"thangHieuLuc\":\"2027-01\",\"bacGia\":"
				+ "[{\"denMuc\":\"a\",\"donGia\":-1},{\"denMuc\":5,\"donGia\":\"x\"},{\"denMuc\":1,\"donGia\":1}]}"))
			.extracting(FieldError::field)
			.containsExactly("bacGia[0].denMuc", "bacGia[0].donGia", "bacGia[1].donGia", "bacGia[2].denMuc");
	}

	@Test
	void docDungDonGiaVaBacHopLe() {
		NhapLieuBieuPhi.BanHanh xe = NhapLieuBieuPhi.banHanh(
				JSON.readTree(
						"{\"khoan\":\" gui_xe_may \",\"thangHieuLuc\":\"2026-12\",\"donGia\":120000,\"canCu\":\"  \"}"),
				HIEN_TAI);
		assertThat(xe.khoan()).isEqualTo(KhoanBieuPhi.GUI_XE_MAY);
		assertThat(xe.thang()).isEqualTo(YearMonth.of(2026, 12));
		assertThat(xe.donGia()).isEqualTo(120000L);
		assertThat(xe.canCu()).isNull();
		NhapLieuBieuPhi.BanHanh dien = NhapLieuBieuPhi.banHanh(
				JSON.readTree("{\"khoan\":\"DIEN\",\"thangHieuLuc\":\"2028-12\",\"canCu\":\"QĐ 01\",\"bacGia\":"
						+ "[{\"denMuc\":50,\"donGia\":1900},{\"denMuc\":100,\"donGia\":2000},{\"donGia\":2300}]}"),
				HIEN_TAI);
		assertThat(dien.donGia()).isNull();
		assertThat(dien.canCu()).isEqualTo("QĐ 01");
		assertThat(dien.bac()).containsExactly(new NhapLieuBacGia.Bac(50, 1900), new NhapLieuBacGia.Bac(100, 2000),
				new NhapLieuBacGia.Bac(null, 2300));
		NhapLieuBieuPhi.BanHanh phang = NhapLieuBieuPhi.banHanh(
				JSON.readTree("{\"khoan\":\"NUOC\",\"thangHieuLuc\":\"2026-12\",\"bacGia\":[{\"donGia\":9000}]}"),
				HIEN_TAI);
		assertThat(phang.bac()).containsExactly(new NhapLieuBacGia.Bac(null, 9000));
	}

	@Test
	void thangDungBienHaiNamVaThangDaQuaVanDocDuoc() {
		assertThat(NhapLieuBieuPhi
			.banHanh(JSON.readTree("{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2028-12\",\"donGia\":1}"), HIEN_TAI)
			.thang()).isEqualTo(YearMonth.of(2028, 12));
		// tháng quá khứ không bị chặn ở bước đọc: 422 là việc của service
		assertThat(NhapLieuBieuPhi
			.banHanh(JSON.readTree("{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2020-01\",\"donGia\":1}"), HIEN_TAI)
			.thang()).isEqualTo(YearMonth.of(2020, 1));
	}

	@ParameterizedTest(name = "body {0}")
	@MethodSource("bodyKhongPhaiObject")
	void bodyKhongPhaiObjectLa400KhongMucLoi(String ten, byte[] body) {
		assertThat(loiCua(() -> NhapLieuBieuPhi.docObject(JSON, body))).isEmpty();
	}

	static Stream<Arguments> bodyKhongPhaiObject() {
		return Stream.of(Arguments.of("null", null), Arguments.of("rỗng", new byte[0]),
				Arguments.of("hỏng", "{\"khoan\":".getBytes()), Arguments.of("mảng", "[]".getBytes()),
				Arguments.of("giá trị đơn", "5".getBytes()), Arguments.of("chuỗi", "\"x\"".getBytes()));
	}

	@Test
	void bodyObjectGiuNguyenTiengVietVaBoQuaTruongLa() {
		JsonNode cay = NhapLieuBieuPhi.docObject(JSON,
				"{\"lyDo\":\"Nhập nhầm tháng\",\"la\":1}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		assertThat(NhapLieuBieuPhi.lyDoHuy(cay)).isEqualTo("Nhập nhầm tháng");
	}

	@Test
	void lyDoHuySaiRaDungCau() {
		assertThat(loiCua(() -> NhapLieuBieuPhi.lyDoHuy(JSON.readTree("{}"))))
			.containsExactly(new FieldError("lyDo", "Vui lòng nhập lý do hủy"));
		assertThat(loiCua(() -> NhapLieuBieuPhi.lyDoHuy(JSON.readTree("{\"lyDo\":\"  \"}"))))
			.containsExactly(new FieldError("lyDo", "Vui lòng nhập lý do hủy"));
		assertThat(loiCua(() -> NhapLieuBieuPhi.lyDoHuy(JSON.readTree("{\"lyDo\":7}"))))
			.containsExactly(new FieldError("lyDo", "Lý do không hợp lệ"));
		assertThat(loiCua(() -> NhapLieuBieuPhi.lyDoHuy(JSON.readTree("{\"lyDo\":\"" + "a".repeat(501) + "\"}"))))
			.containsExactly(new FieldError("lyDo", "Lý do tối đa 500 ký tự"));
	}

	@Test
	void maBieuPhiTrenDuongDanChuanHoa() {
		assertThat(NhapLieuBieuPhi.maBieuPhi(" bp00000012 ")).isEqualTo("BP00000012");
		assertThat(NhapLieuBieuPhi.maBieuPhi("BP1")).isNull();
		assertThat(NhapLieuBieuPhi.maBieuPhi(null)).isNull();
		assertThatThrownBy(() -> NhapLieuBieuPhi.lyDoHuy(JSON.readTree("{\"lyDo\":null}")))
			.isInstanceOf(ApiException.class);
	}

}
