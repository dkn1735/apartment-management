package vn.edu.hust.chungcu.chiso;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;

/**
 * Giới hạn dung lượng qua Tomcat thật: MockMvc không áp giới hạn multipart và không cắt
 * kết nối (spec 0021, AC-3).
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({ "dev", "seed", "test" })
class AnhCongThatIntegrationTest {

	private static final String BIEN = "ranh-gioi-thu";

	private static final int MB = 1024 * 1024;

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

	@LocalServerPort
	int cong;

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void setUp() {
		KhoaTamTestSupport.datLai(this.jdbc);
	}

	@AfterEach
	void tearDown() {
		this.jdbc.update("DELETE FROM tep_luu_tru WHERE gan_luc IS NULL");
	}

	// covers: AC-3
	@Test
	void quaGioiHanNhanVoBocChuKhongBiCatKetNoi() throws Exception {
		String kyThuat = dangNhap("0900000003");

		for (int dungLuong : new int[] { 11 * MB, 25 * MB }) {
			HttpResponse<String> kq = tai(kyThuat, dungLuong);
			assertThat(kq.statusCode()).as("%d byte", dungLuong).isEqualTo(413);
			JsonNode body = JSON.readTree(kq.body());
			assertThat(body.get("errorCode").asString()).isEqualTo("PAYLOAD_TOO_LARGE");
			assertThat(body.get("message").asString()).isEqualTo("Tệp quá lớn so với giới hạn cho phép.");
		}
		assertThat(tai(kyThuat, 9 * MB).statusCode()).isEqualTo(201);
	}

	// covers: AC-3. Nếu multipart bị đọc trước khi kiểm quyền thì 25 MB sẽ ra 413
	@Test
	void khongCoQuyenBiChanTruocKhiDocBody() throws Exception {
		HttpResponse<String> keToan = tai(dangNhap("0900000004"), 25 * MB);
		assertThat(keToan.statusCode()).isEqualTo(403);
		assertThat(JSON.readTree(keToan.body()).get("errorCode").asString()).isEqualTo("FORBIDDEN");

		assertThat(tai(null, 25 * MB).statusCode()).isEqualTo(401);
	}

	private HttpResponse<String> tai(String token, int dungLuong) throws IOException, InterruptedException {
		ByteArrayOutputStream body = new ByteArrayOutputStream(dungLuong + 256);
		body.write(("--" + BIEN + "\r\nContent-Disposition: form-data; name=\"tep\"; filename=\"a.jpg\"\r\n"
				+ "Content-Type: image/jpeg\r\n\r\n")
			.getBytes(StandardCharsets.US_ASCII));
		body.write(Arrays.copyOf(AnhApi.JPEG, dungLuong));
		body.write(("\r\n--" + BIEN + "--\r\n").getBytes(StandardCharsets.US_ASCII));
		HttpRequest.Builder request = HttpRequest.newBuilder(uri(AnhApi.DUONG_DAN))
			.header("Content-Type", "multipart/form-data; boundary=" + BIEN)
			.header("X-Requested-With", "XMLHttpRequest")
			.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
		if (token != null) {
			request.header("Cookie", "access_token=" + token);
		}
		return this.http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
	}

	private String dangNhap(String taiKhoan) throws IOException, InterruptedException {
		String json = JSON.writeValueAsString(java.util.Map.of("taiKhoan", taiKhoan, "matKhau", AuthApi.MAT_KHAU_SEED));
		HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/auth/login"))
			.header("Content-Type", "application/json")
			.header("X-Requested-With", "XMLHttpRequest")
			.POST(HttpRequest.BodyPublishers.ofString(json))
			.build();
		return this.http.send(request, HttpResponse.BodyHandlers.discarding())
			.headers()
			.allValues("Set-Cookie")
			.stream()
			.filter(cookie -> cookie.startsWith("access_token="))
			.map(cookie -> cookie.substring("access_token=".length(), cookie.indexOf(';')))
			.findFirst()
			.orElseThrow();
	}

	private URI uri(String duongDan) {
		return URI.create("http://localhost:" + this.cong + duongDan);
	}

}
