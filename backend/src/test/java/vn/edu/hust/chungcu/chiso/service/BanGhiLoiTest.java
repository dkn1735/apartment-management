package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;
import vn.edu.hust.chungcu.common.error.ApiException;

/** Đổi lỗi ràng buộc của cột ảnh khi lọt qua bước gắn (spec 0021, AC-4). */
class BanGhiLoiTest {

	// covers: AC-4
	@ParameterizedTest(name = "{1}")
	@CsvSource({ "23505, uq_bgcs_anh_minh_chung", "23503, fk_bgcs_anh_minh_chung" })
	void rangBuocCuaAnhThanhTepKhongGanDuoc(String sqlState, String rangBuoc) {
		assertThat(BanGhiLoi.dich(viPham(sqlState, rangBuoc))).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.getErrorCode()).isEqualTo("TEP_KHONG_GAN_DUOC"));
	}

	// covers: AC-4
	@ParameterizedTest(name = "{1}")
	@CsvSource({ "23503, fk_khac", "23505, uq_khac", "23514, fk_bgcs_anh_minh_chung" })
	void rangBuocKhacGiuNguyenLoi(String sqlState, String rangBuoc) {
		DataIntegrityViolationException loi = viPham(sqlState, rangBuoc);

		assertThat(BanGhiLoi.dich(loi)).isSameAs(loi);
	}

	private static DataIntegrityViolationException viPham(String sqlState, String rangBuoc) {
		String thongDiep = "SERROR\0C" + sqlState + "\0Mthử\0n" + rangBuoc + "\0";
		return new DataIntegrityViolationException("thử", new PSQLException(new ServerErrorMessage(thongDiep)));
	}

}
