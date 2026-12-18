package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.text.Normalizer;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.hotro.dto.GuiPhieuHoTroRequest;

/** Chuẩn hóa và luật độ dài của phiếu hỗ trợ (spec 0038, AC-2). */
class NhapLieuPhieuHoTroTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	@Test
	void chuanHoaNfcCatKhoangTrangVaGiuXuongDong() {
		String tieuDeNfd = Normalizer.normalize("  Hỏng đèn  ", Normalizer.Form.NFD);
		NhapLieuPhieuHoTro.GuiPhieu nhap = NhapLieuPhieuHoTro.guiPhieu(yeuCau("\"a-0101\"", "\"Kỹ thuật\"",
				JSON.writeValueAsString(tieuDeNfd), "\"dòng một\\ndòng  hai\"", "\"  \""));

		assertThat(nhap.maCanHo()).isEqualTo("A-0101");
		assertThat(nhap.tieuDe()).isEqualTo("Hỏng đèn")
			.isEqualTo(Normalizer.normalize("Hỏng đèn", Normalizer.Form.NFC));
		assertThat(nhap.moTaChiTiet()).isEqualTo("dòng một\ndòng  hai");
		assertThat(nhap.viTri()).isNull();
	}

	@Test
	void doDaiDemTheoCodePoint() {
		String emoji = "\"" + "😀".repeat(5) + "\"";
		NhapLieuPhieuHoTro.GuiPhieu nhap = NhapLieuPhieuHoTro
			.guiPhieu(yeuCau("\"A-0101\"", "\"Dịch vụ\"", emoji, "\"mô tả đủ dài rồi\"", "null"));
		assertThat(nhap.tieuDe()).hasSize(10);
	}

	@Test
	void saiNhieuTruongThiBaoDungThuTuVaCau() {
		assertThatThrownBy(() -> NhapLieuPhieuHoTro
			.guiPhieu(yeuCau("null", "\"Khác\"", "\"abcd\"", "\"" + "x".repeat(4001) + "\"", "123")))
			.isInstanceOfSatisfying(ApiException.class, (ex) -> {
				assertThat(ex.getErrors()).extracting((e) -> e.field())
					.containsExactly("maCanHo", "phanLoaiSuCo", "tieuDe", "moTaChiTiet", "viTri");
				assertThat(ex.getErrors()).extracting((e) -> e.message())
					.containsExactly("Vui lòng chọn căn hộ", "Vui lòng chọn phân loại hợp lệ",
							"Tiêu đề dài từ 5 đến 200 ký tự", "Mô tả dài từ 10 đến 4000 ký tự",
							"Vị trí dài tối đa 200 ký tự");
			});
	}

	// AC-2
	@Test
	void maTicketChiNhanDangTkVaTamSo() {
		assertThat(NhapLieuPhieuHoTro.maTicket(" tk00000012 ")).isEqualTo("TK00000012");
		assertThat(NhapLieuPhieuHoTro.maTicket("TK1234")).isNull();
		assertThat(NhapLieuPhieuHoTro.maTicket("LS00000001")).isNull();
	}

	// AC-2: biên độ dài 5..200 cho tiêu đề, 10..4000 cho mô tả, tối đa 200 cho vị trí và
	// đủ 4 phân loại
	@Test
	void chapNhanDoDaiBienVaBonPhanLoaiHopLe() {
		for (String phanLoai : new String[] { "Kỹ thuật", "An ninh", "Vệ sinh", "Dịch vụ" }) {
			NhapLieuPhieuHoTro.GuiPhieu nhap = NhapLieuPhieuHoTro
				.guiPhieu(yeuCau("\"A-0101\"", JSON.writeValueAsString(phanLoai), "\"" + "a".repeat(200) + "\"",
						"\"" + "b".repeat(4000) + "\"", "\"" + "v".repeat(200) + "\""));
			assertThat(nhap.phanLoaiSuCo()).isEqualTo(phanLoai);
		}
		NhapLieuPhieuHoTro.GuiPhieu toiThieu = NhapLieuPhieuHoTro
			.guiPhieu(yeuCau("\"A-0101\"", "\"An ninh\"", "\"abcde\"", "\"1234567890\"", "null"));
		assertThat(toiThieu.tieuDe()).hasSize(5);
		assertThat(toiThieu.moTaChiTiet()).hasSize(10);
	}

	private static GuiPhieuHoTroRequest yeuCau(String maCanHo, String phanLoai, String tieuDe, String moTa,
			String viTri) {
		String json = "{\"maCanHo\":%s,\"phanLoaiSuCo\":%s,\"tieuDe\":%s,\"moTaChiTiet\":%s,\"viTri\":%s}"
			.formatted(maCanHo, phanLoai, tieuDe, moTa, viTri);
		return JSON.readValue(json, GuiPhieuHoTroRequest.class);
	}

}
