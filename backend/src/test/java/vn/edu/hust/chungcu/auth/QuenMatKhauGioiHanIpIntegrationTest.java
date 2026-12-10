package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.chungcu.auth.repository.QuenMatKhauRepository;
import vn.edu.hust.chungcu.auth.service.GioiHanIpQuenMatKhauService;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Giới hạn yêu cầu quên mật khẩu theo IP (spec 0031, AC-1 tới AC-10, AC-12): giữ lượt
 * trước mọi bước, đếm mọi nhánh, cửa sổ, song song, nhật ký, log, dọn.
 */
@ExtendWith(OutputCaptureExtension.class)
class QuenMatKhauGioiHanIpIntegrationTest extends QuenMatKhauTestBase {

	private static final String IP_A = "203.0.113.7";

	private static final String IP_B = "203.0.113.8";

	@MockitoSpyBean
	QuenMatKhauRepository quenMatKhauRepository;

	@Autowired
	GioiHanIpQuenMatKhauService dich;

	// AC-1, AC-2: 10 lượt 200, lượt 11 là 429; IP khác vẫn nhận email
	@Test
	void muoiLuotThuongRoiChanNhungIpKhacVanNhanEmail() throws Exception {
		for (int i = 0; i < 10; i++) {
			goi(IP_A, "khong-co-" + i + "@chungcu.test").andExpect(status().isOk());
		}
		assertThat(dong(IP_A).get("khoa_tam_den")).isNotNull();
		expectChan(goi(IP_A, "khong-co-11@chungcu.test"), 3600);

		goi(IP_B, this.tk.email()).andExpect(status().isOk());
		QuenMatKhauThu.choEmail(this.greenMail, 1);
		assertThat(soYeuCau()).isEqualTo(1);
	}

	// AC-2, AC-3: ba loại email cho cùng response, không chạm tài khoản, không nhật ký
	@Test
	void chanKhongLoTaiKhoanVaKhongGhiGi() throws Exception {
		TaiKhoanThu.TaiKhoan khoa = this.taiKhoan.tao(this.passwordEncoder.encode("x"), "Tạm khóa");
		chan(IP_A);
		String maLog = new NhatKyDb(this.jdbc).maLogCuoi();
		clearInvocations(this.quenMatKhauRepository);
		Map<String, Object> coTaiKhoan = phanHoi(goi(IP_A, this.tk.email()));
		Map<String, Object> khongCo = phanHoi(goi(IP_A, "khong-ai@chungcu.test"));
		Map<String, Object> tamKhoa = phanHoi(goi(IP_A, khoa.email()));
		assertThat(coTaiKhoan.get("status")).isEqualTo(429);
		assertThat(khongCo).isEqualTo(coTaiKhoan);
		assertThat(tamKhoa).isEqualTo(coTaiKhoan);
		verify(this.quenMatKhauRepository, never()).timTheoEmail(anyString());
		assertThat(soYeuCau()).isZero();
		Thread.sleep(300);
		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
		assertThat(new NhatKyDb(this.jdbc).toanBoSau(maLog)).isEmpty();
		this.clock.advance(Duration.ofMinutes(10));
		expectChan(goi(IP_A, this.tk.email()), 3000);
	}

	// AC-1: 400 không giữ lượt, kể cả khi đang chặn
	@Test
	void emailSaiDinhDangKhongTinhLuot() throws Exception {
		goi(IP_A, "khong-phai-email").andExpect(status().isBadRequest());
		assertThat(dong(IP_A)).isNull();
		chan(IP_A);
		Object den = dong(IP_A).get("khoa_tam_den");
		goi(IP_A, "khong-phai-email").andExpect(status().isBadRequest());
		assertThat(dong(IP_A).get("khoa_tam_den")).isEqualTo(den);
	}

	// AC-4, AC-8: 10 yêu cầu cho cùng email thật trong một phút, chỉ một dòng, lần 11 là
	// 429
	@Test
	void demMoiNhanhCuaLuong0010() throws Exception {
		for (int i = 0; i < 10; i++) {
			goi(IP_A, this.tk.email()).andExpect(status().isOk());
		}
		assertThat(soYeuCau()).isEqualTo(1);
		expectChan(goi(IP_A, this.tk.email()), 3600);
	}

	// AC-5: cửa sổ trượt theo lượt gần nhất
	@Test
	void cuaSoDem() throws Exception {
		for (int i = 0; i < 9; i++) {
			goi(IP_A, "khong-co@chungcu.test");
		}
		this.clock.advance(Duration.ofMinutes(60));
		goi(IP_A, "khong-co@chungcu.test").andExpect(status().isOk());
		assertThat(dong(IP_A).get("so_yeu_cau")).isEqualTo(1);
		assertThat(dong(IP_A).get("khoa_tam_den")).isNull();

		QuenMatKhauThu.datLai(this.jdbc, this.greenMail, this.emailExecutor);
		this.clock.reset();
		for (int i = 0; i < 9; i++) {
			goi(IP_A, "khong-co@chungcu.test");
		}
		this.clock.advance(Duration.ofMinutes(59).plusSeconds(59));
		goi(IP_A, "khong-co@chungcu.test").andExpect(status().isOk());
		expectChan(goi(IP_A, "khong-co@chungcu.test"), 3600);
		this.clock.advance(Duration.ofMinutes(60));
		goi(IP_A, "khong-co@chungcu.test").andExpect(status().isOk());
		assertThat(dong(IP_A).get("so_yeu_cau")).isEqualTo(1);
	}

	// AC-6: 30 yêu cầu song song, đúng 10 được xử lý
	@Test
	void songSong30YeuCau() throws Exception {
		clearInvocations(this.quenMatKhauRepository);
		RequestBuilder[] requests = IntStream.range(0, 30)
			.mapToObj((i) -> thietLap(
					QuenMatKhauThu.yeuCau((i % 2 == 0) ? "khong-co-" + i + "@chungcu.test" : this.tk.email()), IP_A))
			.toArray(RequestBuilder[]::new);
		List<MvcResult> ketQua = AuthApi.songSong(this.mockMvc, requests);
		assertThat(ketQua.stream().filter((r) -> r.getResponse().getStatus() == 200)).hasSize(10);
		assertThat(ketQua.stream().filter((r) -> r.getResponse().getStatus() == 429)).hasSize(20);
		verify(this.quenMatKhauRepository, times(10)).timTheoEmail(anyString());
		assertThat(dong(IP_A).get("khoa_tam_den")).isNotNull();
	}

	// AC-7: IP đếm riêng, IPv6 cùng /64 đếm chung
	@Test
	void khoaIpDemRiengVaIpv6Gop64() throws Exception {
		chan(IP_A);
		goi(IP_B, "khong-co@chungcu.test").andExpect(status().isOk());
		for (int i = 0; i < 5; i++) {
			goi("2001:db8:1:2::1", "khong-co@chungcu.test").andExpect(status().isOk());
		}
		for (int i = 0; i < 5; i++) {
			goi("2001:db8:1:2:ffff::9", "khong-co@chungcu.test").andExpect(status().isOk());
		}
		expectChan(goi("2001:db8:1:2::77", "khong-co@chungcu.test"), 3600);
		assertThat(dong("2001:db8:1:2:0:0:0:0/64")).isNotNull();
	}

	// AC-9, AC-10: lượt thứ 10 cho email thật ghi hai dòng đúng thứ tự, log không chứa
	// email
	@Test
	void luotThu10GhiNhatKyVaLog(CapturedOutput output) throws Exception {
		for (int i = 0; i < 9; i++) {
			goi(IP_A, "khong-co@chungcu.test");
		}
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);
		String maLog = nhatKy.maLogCuoi();
		goi(IP_A, this.tk.email()).andExpect(status().isOk());
		List<String> loai = this.jdbc.queryForList(
				"SELECT loai_thao_tac FROM nhat_ky_he_thong WHERE ma_log > ? ORDER BY ma_log", String.class, maLog);
		assertThat(loai).containsExactly("AUTH_CHAN_IP_DAT_LAI_MAT_KHAU", "AUTH_YEU_CAU_DAT_LAI_MAT_KHAU");
		Map<String, Object> chanIp = nhatKy.theoDoiTuong("DiaChiIp").getLast();
		assertThat(chanIp.get("ma_nguoi_dung")).isNull();
		assertThat(chanIp.get("dia_chi_ip")).isEqualTo(IP_A);
		assertThat(NhatKyDb.chiTiet(chanIp).get("khoaIp").asString()).isEqualTo(IP_A);
		assertThat(chanIp.get("chi_tiet").toString()).doesNotContain(this.tk.email());

		String maLog2 = nhatKy.maLogCuoi();
		goi(IP_A, this.tk.email()).andExpect(status().isTooManyRequests());
		assertThat(nhatKy.toanBoSau(maLog2)).isEmpty();
		assertThat(output.getAll()).contains("Chặn IP yêu cầu đặt lại mật khẩu: khoaIp=" + IP_A + ", chanDen=")
			.contains("Không tạo yêu cầu đặt lại mật khẩu: lyDo=CHAN_IP, khoaIp=" + IP_A);
		// MockMvc tự in body của request ra console; chỉ kiểm log của ứng dụng
		assertThat(output.getAll().lines().filter((d) -> d.contains("c.auth.service.")))
			.noneMatch((d) -> d.contains(this.tk.email()));
	}

	// AC-9: lượt thứ 10 cho email không có chỉ một dòng chặn
	@Test
	void luotThu10EmailKhongCoChiMotDong() throws Exception {
		for (int i = 0; i < 9; i++) {
			goi(IP_A, "khong-co@chungcu.test");
		}
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);
		String maLog = nhatKy.maLogCuoi();
		goi(IP_A, "khong-co@chungcu.test").andExpect(status().isOk());
		assertThat(this.jdbc.queryForList("SELECT loai_thao_tac FROM nhat_ky_he_thong WHERE ma_log > ?", String.class,
				maLog))
			.containsExactly("AUTH_CHAN_IP_DAT_LAI_MAT_KHAU");
	}

	// AC-12: dọn dòng hết tác dụng, giữ dòng đang chặn
	@Test
	void donDepXoaDongHetTacDung() throws Exception {
		goi(IP_B, "khong-co@chungcu.test");
		chan(IP_A);
		this.clock.advance(Duration.ofMinutes(61));
		assertThat(this.dich.donDep()).isEqualTo(2);
		chan(IP_A);
		this.clock.advance(Duration.ofMinutes(1));
		assertThat(this.dich.donDep()).isZero();
		assertThat(dong(IP_A)).isNotNull();
	}

	private void chan(String ip) throws Exception {
		for (int i = 0; i < 10; i++) {
			goi(ip, "khong-co-" + i + "@chungcu.test");
		}
	}

	private ResultActions goi(String ip, String email) throws Exception {
		return this.mockMvc.perform(thietLap(QuenMatKhauThu.yeuCau(email), ip));
	}

	private static MockHttpServletRequestBuilder thietLap(MockHttpServletRequestBuilder builder, String ip) {
		return builder.with((r) -> {
			r.setRemoteAddr(ip);
			return r;
		});
	}

	private static ResultActions expectChan(ResultActions actions, int retryAfter) throws Exception {
		return actions.andExpect(status().isTooManyRequests())
			.andExpect(header().string("Retry-After", Integer.toString(retryAfter)))
			.andExpect(jsonPath("$.errorCode").value("AUTH_RESET_IP_RATE_LIMITED"))
			.andExpect(jsonPath("$.errors").isEmpty())
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	private Map<String, Object> phanHoi(ResultActions actions) throws Exception {
		MvcResult r = actions.andReturn();
		String body = r.getResponse().getContentAsString().replaceAll("\"(requestId|timestamp)\":\"[^\"]*\",?", "");
		java.util.TreeMap<String, String> headers = new java.util.TreeMap<>();
		r.getResponse()
			.getHeaderNames()
			.stream()
			.filter((h) -> !h.equalsIgnoreCase("Date"))
			.forEach((h) -> headers.put(h, r.getResponse().getHeader(h)));
		headers.remove("X-Request-Id");
		return Map.of("status", r.getResponse().getStatus(), "body", body, "headers", headers);
	}

	private Map<String, Object> dong(String khoa) {
		return this.jdbc.queryForList("SELECT * FROM yeu_cau_dat_lai_ip WHERE khoa_ip = ?", khoa)
			.stream()
			.findFirst()
			.orElse(null);
	}

}
