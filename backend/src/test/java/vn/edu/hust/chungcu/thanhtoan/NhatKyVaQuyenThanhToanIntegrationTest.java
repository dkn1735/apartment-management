package vn.edu.hust.chungcu.thanhtoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Nội dung nhật ký của bốn thao tác ghi (spec 0027, AC-17) và chặn 403 khi người gọi có
 * vai trò kế toán nhưng không có dòng {@code ke_toan}.
 */
class NhatKyVaQuyenThanhToanIntegrationTest extends ThanhToanTestBase {

	// AC-17: mỗi thao tác ghi đúng loại, người làm, đối tượng và chi tiết
	@Test
	void nhatKyGhiDuNoiDungCuaBonThaoTac() throws Exception {
		String tbp = thongBao();
		JsonNode phieu = data(
				lap(phieu(UUID.randomUUID(), List.of(dong(tbp, 604000)))).andExpect(status().isCreated()));
		String soPhieu = phieu.get("soPhieu").asString();
		String gd = phieu.get("dong").get(0).get("maGiaoDich").asString();

		JsonNode thu = nhatKy("THANHTOAN_THU_TIEN_MAT", "PhieuThu:" + soPhieu);
		assertThat(thu.get("soPhieu").asString()).isEqualTo(soPhieu);
		assertThat(thu.get("maCanHo").asString()).isEqualTo(CAN);
		assertThat(thu.get("maCuDan").asString()).isEqualTo(this.maCuDan);
		assertThat(thu.get("dong")).hasSize(1);
		assertThat(thu.get("dong").get(0).get("maThongBaoPhi").asString()).isEqualTo(tbp);
		assertThat(thu.get("dong").get(0).get("soTien").asLong()).isEqualTo(604000);

		chayDoiSoat(Map.of("soPhieu", soPhieu)).andExpect(status().isOk());
		JsonNode doiSoat = nhatKyMoiNhat("THANHTOAN_CHAY_DOI_SOAT", "DoiSoat", soPhieu);
		assertThat(doiSoat.get("soPhieu").asString()).isEqualTo(soPhieu);
		assertThat(doiSoat.get("soGiaoDich").asInt()).isEqualTo(1);
		assertThat(doiSoat.get("khop").asInt()).isEqualTo(1);
		assertThat(doiSoat.get("chenhLech").asInt()).isZero();
		assertThat(doiSoat.get("khongTimThay").asInt()).isZero();

		xacNhan(gd, "Khớp", null).andExpect(status().isOk());
		JsonNode xacNhan = nhatKy("THANHTOAN_XAC_NHAN_GACH_NO", "GiaoDichThanhToan:" + gd);
		assertThat(xacNhan.get("maThongBaoPhi").asString()).isEqualTo(tbp);
		assertThat(xacNhan.get("ketQuaDaXem").asString()).isEqualTo("Khớp");
		assertThat(xacNhan.get("ketQuaThat").asString()).isEqualTo("Khớp");
		assertThat(xacNhan.get("soTien").asLong()).isEqualTo(604000);
		assertThat(xacNhan.get("daThuTruoc").asLong()).isZero();
		assertThat(xacNhan.get("daThuSau").asLong()).isEqualTo(604000);

		huy(gd, "Thu nhầm căn").andExpect(status().isOk());
		JsonNode huy = nhatKy("THANHTOAN_HUY_GIAO_DICH", "GiaoDichThanhToan:" + gd);
		assertThat(huy.get("maThongBaoPhi").asString()).isEqualTo(tbp);
		assertThat(huy.get("lyDo").asString()).isEqualTo("Thu nhầm căn");
		assertThat(huy.get("sauGachNo").asBoolean()).isTrue();
		assertThat(huy.get("daThuTruoc").asLong()).isEqualTo(604000);
		assertThat(huy.get("daThuSau").asLong()).isZero();
	}

	// AC-1: có vai trò kế toán nhưng không có dòng ke_toan thì cả bốn thao tác ghi bị 403
	// và không đổi dữ liệu
	@Test
	void keToanThieuDongKeToanBiChanCaBonThaoTacGhi() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 604000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01")).andExpect(status().isOk());
		String khac = thongBao();
		String maNguoiDung = this.jdbc.queryForObject(
				"SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?", String.class, KE_TOAN);
		String maNv = this.jdbc.queryForObject("SELECT ma_nv FROM ke_toan WHERE ma_nguoi_dung = ?", String.class,
				maNguoiDung);
		this.jdbc.update("UPDATE ke_toan SET ma_nguoi_dung = (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong "
				+ "WHERE so_dien_thoai = '0900000001') WHERE ma_nv = ?", maNv);
		try {
			lap(phieu(UUID.randomUUID(), List.of(dong(khac, 1000)))).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
			chayDoiSoat(Map.of()).andExpect(status().isForbidden());
			xacNhan(gd, "Khớp", null).andExpect(status().isForbidden());
			huy(gd, "Thử").andExpect(status().isForbidden());
		}
		finally {
			this.jdbc.update("UPDATE ke_toan SET ma_nguoi_dung = ? WHERE ma_nv = ?", maNguoiDung, maNv);
		}
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi = ?",
				Long.class, khac))
			.isZero();
		assertThat(this.jdbc.queryForObject(
				"SELECT trang_thai_giao_dich FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?", String.class, gd))
			.isEqualTo("Đang xác minh");
		assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
	}

	/**
	 * Chi tiết của dòng nhật ký duy nhất ứng với loại và đối tượng, kèm kiểm người làm.
	 */
	private JsonNode nhatKy(String loai, String doiTuong) throws Exception {
		List<Map<String, Object>> dong = this.jdbc.queryForList("""
				SELECT n.so_dien_thoai, l.chi_tiet_thay_doi::text AS chi_tiet
				FROM nhat_ky_he_thong l JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = l.ma_nguoi_dung
				WHERE l.loai_thao_tac = ? AND l.doi_tuong_tac_dong = ?""", loai, doiTuong);
		assertThat(dong).hasSize(1);
		assertThat(dong.get(0).get("so_dien_thoai")).isEqualTo(KE_TOAN);
		return JSON.readTree((String) dong.get(0).get("chi_tiet"));
	}

	// Nhật ký không được dọn giữa các test và có test đẩy đồng hồ tiến, nên "mới nhất"
	// theo
	// thời gian có thể là dòng của test khác; lọc thêm theo soPhieu của chính test này
	private JsonNode nhatKyMoiNhat(String loai, String doiTuong, String soPhieu) throws Exception {
		Map<String, Object> dong = this.jdbc.queryForMap("""
				SELECT n.so_dien_thoai, l.chi_tiet_thay_doi::text AS chi_tiet
				FROM nhat_ky_he_thong l JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = l.ma_nguoi_dung
				WHERE l.loai_thao_tac = ? AND l.doi_tuong_tac_dong = ? AND l.chi_tiet_thay_doi ->> 'soPhieu' = ?
				ORDER BY l.thoi_gian_ghi DESC, l.ma_log DESC LIMIT 1""", loai, doiTuong, soPhieu);
		assertThat(dong.get("so_dien_thoai")).isEqualTo(KE_TOAN);
		return JSON.readTree((String) dong.get("chi_tiet"));
	}

}
