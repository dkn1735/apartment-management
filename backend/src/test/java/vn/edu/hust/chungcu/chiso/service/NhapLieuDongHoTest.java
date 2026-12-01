package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.chiso.dto.LapDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.NgungDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.SuaDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.ThayDongHoRequest;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Kiểm tra đọc và chuẩn hóa dữ liệu đầu vào đồng hồ (spec 0017, AC-8, AC-10 đến AC-12).
 */
class NhapLieuDongHoTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final LocalDate HOM_NAY = LocalDate.of(2026, 11, 16);

	@Test
	void maDongHoChuanHoaVaKiemMau() {
		assertThat(NhapLieuDongHo.maDongHo(" dh00000001 ")).isEqualTo("DH00000001");
		assertThat(NhapLieuDongHo.maDongHo("DH123")).isNull();
		assertThat(NhapLieuDongHo.maDongHo(null)).isNull();
	}

	@Test
	void docTruongChiSoBienHopLeVaVuotGioiHan() {
		DocTruong hopLe = new DocTruong();
		assertThat(hopLe.chiSo(JSON.readTree("0"), "chiSoBanDau")).isEqualByComparingTo(new BigDecimal("0.00"));
		assertThat(hopLe.chiSo(JSON.readTree("9999999999.99"), "chiSoBanDau"))
			.isEqualByComparingTo(new BigDecimal("9999999999.99"));
		hopLe.kiemTra();

		for (String sai : new String[] { "-0.01", "10000000000", "1.001", "\"5\"", "1e400", "null" }) {
			DocTruong doc = new DocTruong();
			assertThat(doc.chiSo(JSON.readTree(sai), "chiSoBanDau")).isNull();
			assertThatThrownBy(doc::kiemTra).isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
				.isEqualTo(java.util.List.of("chiSoBanDau"));
		}
	}

	@Test
	void docTruongSoSeriVaDoDaiCodePoint() {
		DocTruong ok = new DocTruong();
		assertThat(ok.soSeri(JSON.valueToTree("  ab\t12-./  "))).isEqualTo("AB12-./");
		assertThat(ok.soSeri(JSON.valueToTree("   "))).isNull();
		assertThat(ok.soSeri(JSON.valueToTree("A".repeat(50)))).hasSize(50);
		String tramNamMuoi = Normalizer.normalize("é".repeat(150), Normalizer.Form.NFD);
		assertThat(ok.chuoiBatBuoc(JSON.valueToTree(tramNamMuoi), "viTriLapDat", 150, "Thiếu")).hasSize(150);
		ok.kiemTra();

		DocTruong sai = new DocTruong();
		assertThat(sai.soSeri(JSON.valueToTree("A".repeat(51)))).isNull();
		assertThat(sai.soSeri(JSON.valueToTree("ĐH-1"))).isNull();
		assertThat(sai.soSeri(JSON.readTree("123"))).isNull();
		assertThat(sai.chuoi(JSON.valueToTree("😀".repeat(151)), "viTriLapDat", 150)).isNull();
		assertThatThrownBy(sai::kiemTra).isInstanceOf(ApiException.class)
			.satisfies(ex -> assertThat(((ApiException) ex).getErrors()).hasSize(4));
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"2026-02-29\"", "\"2026-11-17\"", "\"16-11-2026\"", "123" })
	void docTruongNgayKhongHopLe(String raw) {
		DocTruong doc = new DocTruong();
		assertThat(doc.ngay(JSON.readTree(raw), "ngayLapDat", HOM_NAY, HOM_NAY)).isNull();
		assertThatThrownBy(doc::kiemTra).isInstanceOf(ApiException.class);
	}

	@Test
	void lapVaSuaDungMacDinhVaThuTuLoi() {
		LapDongHoRequest reqLap = new LapDongHoRequest(JSON.valueToTree("a-0101"), null, JSON.valueToTree("Điện"),
				JSON.valueToTree(" Tủ điện "), null, JSON.readTree("12.5"), null);
		NhapLieuDongHo.Lap lap = NhapLieuDongHo.lap(reqLap, HOM_NAY);
		assertThat(lap.maCanHo()).isEqualTo("A-0101");
		assertThat(lap.ngayLapDat()).isEqualTo(HOM_NAY);
		assertThat(lap.chiSoBanDau()).isEqualByComparingTo("12.50");

		SuaDongHoRequest reqSua = new SuaDongHoRequest(JSON.valueToTree("Tủ"), null, JSON.readTree("0"), null);
		assertThatThrownBy(() -> NhapLieuDongHo.sua(reqSua, HOM_NAY)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(java.util.List.of("ngayLapDat"));
	}

	@Test
	void ngungVaThayKiemKhongDocDuocVaViTriTuyChon() {
		NgungDongHoRequest saiKieu = new NgungDongHoRequest(null, JSON.readTree("10"), JSON.valueToTree("true"),
				JSON.valueToTree("Hỏng"));
		assertThatThrownBy(() -> NhapLieuDongHo.ngung(saiKieu, HOM_NAY)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(java.util.List.of("khongDocDuoc"));

		JsonNode trang = JSON.valueToTree("   ");
		ThayDongHoRequest hopLe = new ThayDongHoRequest(null, null, JSON.valueToTree(true), JSON.valueToTree("Hỏng"),
				JSON.readTree("0"), null, trang);
		NhapLieuDongHo.Thay thay = NhapLieuDongHo.thay(hopLe, HOM_NAY);
		assertThat(thay.ngung().khongDocDuoc()).isTrue();
		assertThat(thay.ngung().chiSoCuoi()).isNull();
		assertThat(thay.ngung().ngayNgung()).isEqualTo(HOM_NAY);
		assertThat(thay.viTriLapDat()).isNull();
	}

}
