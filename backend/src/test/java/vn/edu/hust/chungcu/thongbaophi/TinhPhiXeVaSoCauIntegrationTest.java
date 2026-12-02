package vn.edu.hust.chungcu.thongbaophi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.phuongtien.service.XeTinhPhiService;
import vn.edu.hust.chungcu.thongbaophi.service.TinhPhiService;

/**
 * Phí xe theo lịch sử trạng thái, số câu SQL và dữ liệu mẫu (spec 0024, AC-6, AC-13,
 * AC-17, AC-21).
 */
class TinhPhiXeVaSoCauIntegrationTest extends TinhPhiTestBase {

	@Autowired
	XeTinhPhiService xeTinhPhi;

	@Autowired
	TinhPhiService tinhPhi;

	@MockitoSpyBean
	JdbcClient jdbcClient;

	// AC-6, AC-17
	@Test
	void xeTinhPhiKhiCoItNhatMotNgayDangHoatDongTrongKy() throws Exception {
		String can = canHo();
		// Hủy từ ngày 1 tháng sau: vẫn tính kỳ trước
		String huySau = xe(can, "Xe máy", "Đã hủy");
		lichSu(huySau, "Đang hoạt động", "2026-01-01", "08:00:00");
		lichSu(huySau, "Đã hủy", "2026-11-01", "09:00:00");
		// Tạm dừng cả kỳ: không tính
		String tamDung = xe(can, "Xe máy", "Tạm dừng");
		lichSu(tamDung, "Đang hoạt động", "2026-01-01", "08:00:00");
		lichSu(tamDung, "Tạm dừng", "2026-09-15", "08:00:00");
		// Kích hoạt đúng ngày cuối kỳ: tính
		String ngayCuoi = xe(can, "Xe máy", "Đang hoạt động");
		lichSu(ngayCuoi, "Chờ duyệt", "2026-09-01", "08:00:00");
		lichSu(ngayCuoi, "Đang hoạt động", "2026-10-31", "17:00:00");
		// Hai lần đổi cùng ngày: lấy dòng cuối của ngày, nên Tạm dừng thắng và không tính
		String haiLan = xe(can, "Xe máy", "Tạm dừng");
		lichSu(haiLan, "Chờ duyệt", "2026-09-01", "08:00:00");
		lichSu(haiLan, "Đang hoạt động", "2026-10-10", "08:00:00");
		lichSu(haiLan, "Tạm dừng", "2026-10-10", "15:00:00");
		// Hoạt động một ngày rồi tạm dừng: vẫn tính (ít nhất một ngày)
		String motNgay = xe(can, "Xe máy", "Tạm dừng");
		lichSu(motNgay, "Chờ duyệt", "2026-09-01", "08:00:00");
		lichSu(motNgay, "Đang hoạt động", "2026-10-10", "08:00:00");
		lichSu(motNgay, "Tạm dừng", "2026-10-11", "08:00:00");
		// Hủy ngày cuối kỳ trước, chờ duyệt, từ chối: không tính
		String huyTruoc = xe(can, "Xe máy", "Đã hủy");
		lichSu(huyTruoc, "Đang hoạt động", "2026-01-01", "08:00:00");
		lichSu(huyTruoc, "Đã hủy", "2026-09-30", "08:00:00");
		String choDuyet = xe(can, "Ô tô", "Chờ duyệt");
		lichSu(choDuyet, "Chờ duyệt", "2026-10-01", "08:00:00");
		String tuChoi = xe(can, "Xe đạp", "Từ chối");
		lichSu(tuChoi, "Từ chối", "2026-10-01", "08:00:00");
		// Chưa tồn tại vào ngày đầu kỳ và không bao giờ hoạt động trong kỳ
		String sauKy = xe(can, "Xe máy điện", "Đang hoạt động");
		lichSu(sauKy, "Đang hoạt động", "2026-11-01", "08:00:00");

		assertThat(this.xeTinhPhi.theoKy(YearMonth.of(2026, 10), List.of(can)))
			.isEqualTo(Map.of(can, Map.of("Xe máy", 3)));
		assertThat(this.xeTinhPhi.theoKy(YearMonth.of(2026, 10), List.of())).isEmpty();
		// Kỳ 11: xe hủy từ 01/11 và xe vừa kích hoạt đổi chỗ
		assertThat(this.xeTinhPhi.theoKy(YearMonth.of(2026, 11), List.of(can)).get(can))
			.isEqualTo(Map.of("Xe máy", 1, "Xe máy điện", 1));

		chayKy(KY).andExpect(status().isOk());
		assertThat(dong(maThongBao(can))).containsExactly("PHI_QUAN_LY=480000", "GUI_XE_MAY=300000");
	}

	// AC-13
	@Test
	void soCauSqlKhongTangTheoSoCan() throws Exception {
		for (int i = 0; i < 5; i++) {
			String can = canHo();
			String x = xe(can, "Xe máy", "Đang hoạt động");
			lichSu(x, "Đang hoạt động", "2026-01-01", "08:00:00");
			banGhi(dongHo(can, "Điện"), KY, "0", "120", GHI_NHAN);
		}
		long it = demCauSql();
		this.jdbc.update("DELETE FROM doan_tinh_phi");
		this.jdbc.update("DELETE FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi IN "
				+ "(SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE " + NGOAI_DU_LIEU_MAU + ")");
		this.jdbc.update("DELETE FROM thong_bao_phi WHERE " + NGOAI_DU_LIEU_MAU);
		// Gần hai nghìn căn: 20 tầng, mỗi tầng 99 căn
		this.jdbc.update("""
				INSERT INTO tang (ma_tang, ma_toa_nha, so_tang)
				SELECT ?::text || '-' || lpad(n::text, 2, '0'), ?, n FROM generate_series(4, 20) n""", this.toa,
				this.toa);
		this.jdbc.update("""
				INSERT INTO can_ho (ma_can_ho, ma_tang, dien_tich, trang_thai_su_dung)
				SELECT t.ma_tang || lpad(c::text, 2, '0'), t.ma_tang, 50, 'Đang sử dụng'
				FROM tang t CROSS JOIN generate_series(2, 99) c
				WHERE t.ma_toa_nha = ? AND t.so_tang >= 2""", this.toa);
		long soCan = this.jdbc.queryForObject("SELECT count(*) FROM can_ho WHERE ma_tang LIKE ?", Long.class,
				this.toa + "-%");
		assertThat(soCan).isGreaterThan(1800);

		long nhieu = demCauSql();

		assertThat(nhieu).isEqualTo(it);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi WHERE ma_can_ho LIKE ?", Long.class,
				this.toa + "-%"))
			.isEqualTo(soCan);
	}

	private long demCauSql() {
		PhamViTruyCap phamVi = new PhamViTruyCap(this.jdbc.queryForObject("""
				SELECT n.ma_nguoi_dung FROM nguoi_dung_he_thong n WHERE n.so_dien_thoai = ?""", String.class, KE_TOAN),
				Set.of(VaiTro.KE_TOAN), List.of(this.toa), List.of());
		Mockito.clearInvocations(this.jdbcClient);
		this.tinhPhi.chay(phamVi, ("{\"kyTinhPhi\":\"" + KY + "\",\"hanThanhToan\":\"" + HAN + "\"}").getBytes());
		return Mockito.mockingDetails(this.jdbcClient)
			.getInvocations()
			.stream()
			.filter(i -> i.getMethod().getName().equals("sql"))
			.count();
	}

	// AC-21: dữ liệu mẫu tính được từ kỳ 2026-01, không lỗi thiếu giá
	@Test
	void duLieuMauTinhPhiKy202606CoDongXe() throws Exception {
		JsonNode kq = data(chayKy("2026-06").andExpect(status().isOk()));
		assertThat(kq.get("soTao").asInt()).isGreaterThan(0);
		assertThat(this.jdbc.queryForList("""
				SELECT DISTINCT c.khoan_phi FROM chi_tiet_khoan_phi c JOIN thong_bao_phi t
				ON t.ma_thong_bao_phi = c.ma_thong_bao_phi WHERE t.ky_tinh_phi = '2026-06'""", String.class))
			.contains("PHI_QUAN_LY", "GUI_XE_O_TO", "GUI_XE_DAP");
		// Chạy lại seed (mô phỏng bằng chính câu SQL) không nhân đôi lịch sử
		long truoc = this.jdbc.queryForObject("SELECT count(*) FROM lich_su_trang_thai_phuong_tien", Long.class);
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM phuong_tien p WHERE p.ma_can_ho IN ('A-0101', 'A-0103', 'A-0204')
				AND NOT EXISTS (SELECT 1 FROM lich_su_trang_thai_phuong_tien h WHERE h.ma_phuong_tien = p.ma_phuong_tien
				AND h.tu_ngay <= DATE '2026-01-01')""", Long.class)).isZero();
		assertThat(truoc).isGreaterThanOrEqualTo(7);
	}

}
