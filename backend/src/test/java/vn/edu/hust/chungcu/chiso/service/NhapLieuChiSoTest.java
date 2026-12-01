package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.BooleanNode;
import tools.jackson.databind.node.DoubleNode;
import tools.jackson.databind.node.IntNode;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.StringNode;
import vn.edu.hust.chungcu.chiso.dto.GhiChiSoRequest;
import vn.edu.hust.chungcu.chiso.dto.SuaChiSoRequest;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Chuẩn hóa và kiểm tra đầu vào ghi và sửa chỉ số (spec 0018, AC-4, AC-7). */
class NhapLieuChiSoTest {

	// covers: AC-7
	@Test
	void maBanGhiChuanHoaChuThuongVaKhoangTrangVaTuChoiSaiMau() {
		assertThat(NhapLieuChiSo.maBanGhi("  bg00000012 \n")).isEqualTo("BG00000012");
		assertThat(NhapLieuChiSo.maBanGhi(null)).isNull();
		assertThat(NhapLieuChiSo.maBanGhi("   ")).isNull();
		assertThat(NhapLieuChiSo.maBanGhi("BG123")).isNull();
		assertThat(NhapLieuChiSo.maBanGhi("DH00000012")).isNull();
	}

	// covers: AC-4
	@Test
	void ghiChuanHoaMaDongHoVaChoPhepBoTrongXacNhan() {
		GhiChiSoRequest req = new GhiChiSoRequest(StringNode.valueOf(" dh00000001 "), StringNode.valueOf("2026-11"),
				DoubleNode.valueOf(123.45), NullNode.getInstance(), null, null);

		NhapLieuChiSo.Ghi kq = NhapLieuChiSo.ghi(req);

		assertThat(kq.maDongHo()).isEqualTo("DH00000001");
		assertThat(kq.kyGhiChiSo()).isEqualTo("2026-11");
		assertThat(kq.chiSoHienTai()).isEqualByComparingTo("123.45");
		assertThat(kq.ghiChu()).isNull();
		assertThat(kq.xacNhanBatThuong()).isFalse();
	}

	// covers: AC-4
	@Test
	void ghiTuChoiKyKhongHopLeVaGhiChuQuaDai() {
		GhiChiSoRequest req = new GhiChiSoRequest(StringNode.valueOf("DH00000001"), StringNode.valueOf("2026-13"),
				IntNode.valueOf(100), StringNode.valueOf("a".repeat(501)), BooleanNode.TRUE, null);

		assertThatThrownBy(() -> NhapLieuChiSo.ghi(req)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(List.of("kyGhiChiSo", "ghiChu"));
	}

	// covers: AC-4
	@Test
	void ghiBatBuocGhiChuKhiXacNhanBatThuongVaTuChoiXacNhanKhongPhaiBoolean() {
		GhiChiSoRequest thieuGhiChu = new GhiChiSoRequest(StringNode.valueOf("DH00000001"),
				StringNode.valueOf("2026-01"), IntNode.valueOf(10), StringNode.valueOf("  "), BooleanNode.TRUE, null);
		assertThatThrownBy(() -> NhapLieuChiSo.ghi(thieuGhiChu)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(List.of("ghiChu"));

		GhiChiSoRequest saiKieu = new GhiChiSoRequest(StringNode.valueOf("DH00000001"), StringNode.valueOf("2026-12"),
				IntNode.valueOf(10), null, StringNode.valueOf("yes"), null);
		assertThatThrownBy(() -> NhapLieuChiSo.ghi(saiKieu)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(List.of("xacNhanBatThuong"));
	}

	// covers: AC-7
	@Test
	void suaChoPhepBoTrongGhiChuKhiKhongXacNhanVaBatBuocLyDo() {
		JsonNode vang = NullNode.getInstance();
		SuaChiSoRequest hopLe = new SuaChiSoRequest(IntNode.valueOf(200), vang, StringNode.valueOf("  Gõ nhầm  "), vang,
				null);
		NhapLieuChiSo.Sua kq = NhapLieuChiSo.sua(hopLe);
		assertThat(kq.chiSoHienTai()).isEqualByComparingTo("200");
		assertThat(kq.ghiChu()).isNull();
		assertThat(kq.lyDo()).isEqualTo("Gõ nhầm");
		assertThat(kq.xacNhanBatThuong()).isFalse();

		SuaChiSoRequest thieuLyDo = new SuaChiSoRequest(IntNode.valueOf(200), vang, StringNode.valueOf("   "), vang,
				null);
		assertThatThrownBy(() -> NhapLieuChiSo.sua(thieuLyDo)).isInstanceOf(ApiException.class)
			.extracting(ex -> ((ApiException) ex).getErrors().stream().map(FieldError::field).toList())
			.isEqualTo(List.of("lyDo"));
	}

}
