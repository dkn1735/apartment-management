package vn.edu.hust.chungcu.thanhtoan;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/**
 * Hai request thật chạy song song trên PostgreSQL thật (spec 0027, AC-5, AC-11): xác nhận
 * lặp không gạch nợ hai lần, hai giao dịch của một thông báo cộng đủ, cùng khóa yêu cầu
 * chỉ ra một phiếu.
 */
class DongThoiThanhToanIntegrationTest extends ThanhToanTestBase {

	// AC-11: cùng một giao dịch xác nhận song song cho đúng một 200 và một 409
	@Test
	void haiXacNhanCungGiaoDichChiGachNoMotLan() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 604000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());

		List<Integer> ma = songSong(() -> xacNhan(gd, "Khớp", null).andReturn().getResponse().getStatus(),
				() -> xacNhan(gd, "Khớp", null).andReturn().getResponse().getStatus());

		assertThat(ma).containsExactlyInAnyOrder(200, 409);
		assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");
	}

	// AC-11, AC-18: hai giao dịch khác nhau của cùng thông báo, tổng không mất lần nào
	@Test
	void haiGiaoDichKhacNhauCuaMotThongBaoCongDu() throws Exception {
		String tbp = thongBao();
		String a = lapMotDong(tbp, 300000);
		String b = lapMotDong(tbp, 304000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());

		List<Integer> ma = songSong(() -> xacNhan(a, "Chênh lệch", "Nộp thiếu").andReturn().getResponse().getStatus(),
				() -> xacNhan(b, "Chênh lệch", "Nộp thiếu").andReturn().getResponse().getStatus());

		assertThat(ma).containsExactly(200, 200);
		assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");
	}

	// AC-5: cùng khóa yêu cầu, khác tập thông báo, chạy song song: một phiếu, một 409
	@Test
	void cungKhoaYeuCauSongSongChiRaMotPhieu() throws Exception {
		String a = thongBao();
		String b = thongBao();
		UUID khoa = UUID.randomUUID();

		List<Integer> ma = songSong(
				() -> lap(phieu(khoa, List.of(dong(a, 100000)))).andReturn().getResponse().getStatus(),
				() -> lap(phieu(khoa, List.of(dong(b, 100000)))).andReturn().getResponse().getStatus());

		assertThat(ma).containsExactlyInAnyOrder(201, 409);
		assertThat(this.jdbc.queryForObject("SELECT count(DISTINCT ma_tham_chieu_hoa_don) FROM giao_dich_thanh_toan "
				+ "WHERE ma_yeu_cau_thu = CAST(? AS uuid)", Long.class, khoa.toString()))
			.isEqualTo(1);
	}

	// AC-11, AC-12: hủy và xác nhận cùng một giao dịch đang chờ, chỉ một bên thắng và
	// công nợ khớp với bên thắng
	@Test
	void huyVaXacNhanSongSongChiMotBenThang() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 604000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());

		List<Integer> ma = songSong(() -> xacNhan(gd, "Khớp", null).andReturn().getResponse().getStatus(),
				() -> huy(gd, "Thu nhầm").andReturn().getResponse().getStatus());

		assertThat(ma).containsExactlyInAnyOrder(200, 409);
		String trangThai = this.jdbc.queryForObject(
				"SELECT trang_thai_giao_dich FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?", String.class, gd);
		if (ma.get(0) == 200) {
			assertThat(trangThai).isEqualTo("Thành công");
			assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");
		}
		else {
			assertThat(trangThai).isEqualTo("Đã hủy");
			assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
		}
	}

	// AC-12: hai lệnh hủy song song sau gạch nợ chỉ hoàn số đã thu một lần
	@Test
	void haiLenhHuySauGachNoChiHoanMotLan() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 604000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
		xacNhan(gd, "Khớp", null)
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
		long nhatKyTruoc = soNhatKy("THANHTOAN_HUY_GIAO_DICH");

		List<Integer> ma = songSong(() -> huy(gd, "Lần một").andReturn().getResponse().getStatus(),
				() -> huy(gd, "Lần hai").andReturn().getResponse().getStatus());

		assertThat(ma).containsExactlyInAnyOrder(200, 409);
		assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
		assertThat(soNhatKy("THANHTOAN_HUY_GIAO_DICH")).isEqualTo(nhatKyTruoc + 1);
	}

	private List<Integer> songSong(Callable<Integer> mot, Callable<Integer> hai) throws Exception {
		ExecutorService luong = Executors.newFixedThreadPool(2);
		try {
			CountDownLatch batDau = new CountDownLatch(1);
			List<Future<Integer>> ketQua = new ArrayList<>();
			for (Callable<Integer> viec : List.of(mot, hai)) {
				ketQua.add(luong.submit(() -> {
					batDau.await();
					return viec.call();
				}));
			}
			batDau.countDown();
			List<Integer> ma = new ArrayList<>();
			for (Future<Integer> f : ketQua) {
				ma.add(f.get());
			}
			return ma;
		}
		finally {
			luong.shutdownNow();
		}
	}

}
