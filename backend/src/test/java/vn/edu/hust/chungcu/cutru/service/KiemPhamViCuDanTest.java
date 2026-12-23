package vn.edu.hust.chungcu.cutru.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.node.IntNode;
import tools.jackson.databind.node.NullNode;
import tools.jackson.databind.node.StringNode;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.service.TaiKhoanPhamViService;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;

/**
 * Kiểm tra xác nhận danh tính khi thêm hồ sơ cư dân ngoài phạm vi tòa (spec 0042, AC-14).
 */
class KiemPhamViCuDanTest {

	private static final PhamViTruyCap BQL_A = new PhamViTruyCap("ND00000002", Set.of(VaiTro.BAN_QUAN_LY), List.of("A"),
			List.of());

	private static final ThongTinCuDan CU_DAN_B = new ThongTinCuDan("CD00000002", "ND00000014", "Cao Cư Dân B",
			"0900000014", "b@x.test", "001203000014", "Hoạt động");

	// covers: AC-14
	@Test
	void choPhepKhiCuDanTrongPhamViToaMaKhongCanXacNhan() {
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		when(phamVi.trongPhamViToa(BQL_A, CU_DAN_B.maNguoiDung())).thenReturn(true);
		KiemPhamViCuDan kiem = new KiemPhamViCuDan(phamVi);

		assertThatCode(() -> kiem.kiem(BQL_A, CU_DAN_B, null)).doesNotThrowAnyException();
	}

	// covers: AC-14
	@Test
	void choPhepCuDanNgoaiPhamViKhiKhopSoDienThoaiHoacCccd() {
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		when(phamVi.trongPhamViToa(BQL_A, CU_DAN_B.maNguoiDung())).thenReturn(false);
		KiemPhamViCuDan kiem = new KiemPhamViCuDan(phamVi);

		assertThatCode(() -> kiem.kiem(BQL_A, CU_DAN_B, StringNode.valueOf("+84 900.000-014")))
			.doesNotThrowAnyException();
		assertThatCode(() -> kiem.kiem(BQL_A, CU_DAN_B, StringNode.valueOf("0012 0300 0014")))
			.doesNotThrowAnyException();
	}

	// covers: AC-14
	@Test
	void tra404KhiCuDanNgoaiPhamViMaThieuHoacSaiDinhDanh() {
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		when(phamVi.trongPhamViToa(BQL_A, CU_DAN_B.maNguoiDung())).thenReturn(false);
		KiemPhamViCuDan kiem = new KiemPhamViCuDan(phamVi);

		for (var dinhDanh : List.of(NullNode.getInstance(), IntNode.valueOf(123), StringNode.valueOf(""),
				StringNode.valueOf("0900000099"))) {
			assertThatThrownBy(() -> kiem.kiem(BQL_A, CU_DAN_B, dinhDanh)).isInstanceOfSatisfying(ApiException.class,
					(e) -> {
						assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
						assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.NOT_FOUND);
						assertThat(e.getMessage()).isEqualTo("Không tìm thấy cư dân");
					});
		}
		assertThatThrownBy(() -> kiem.kiem(BQL_A, CU_DAN_B, null)).isInstanceOfSatisfying(ApiException.class, (e) -> {
			assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
		});
	}

}
