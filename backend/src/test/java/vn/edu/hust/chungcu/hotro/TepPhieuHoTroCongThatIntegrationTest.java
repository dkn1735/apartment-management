package vn.edu.hust.chungcu.hotro;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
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
 * Giới hạn dung lượng và giới hạn tệp chưa gắn qua Tomcat thật: MockMvc không áp giới hạn
 * multipart, không cắt kết nối và không ghi tệp tạm (spec 0039, AC-5, AC-6).
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({ "dev", "seed", "test" })
class TepPhieuHoTroCongThatIntegrationTest {

	private static final String BIEN = "ranh-gioi-thu";

	private static final int MB = 1024 * 1024;

	private static final String DUONG_DAN = "/api/v1/support-tickets/upload-attachment";

	private static final byte[] MP4 = { 0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm', 0, 0, 2, 0 };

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
		this.jdbc.update("DELETE FROM tep_luu_tru WHERE muc_dich = 'Minh chứng sự cố' AND gan_luc IS NULL");
	}

	// covers: AC-6, AC-18: 19MB nguyên vẹn, quá trần nhận 413 có vỏ bọc
	@Test
	void videoNguyenVenVaQuaTranNhan413() throws Exception {
		String cuDan = dangNhap("0900000007");

		HttpResponse<String> ok = tai(cuDan, 19 * MB);
		assertThat(ok.statusCode()).isEqualTo(201);
		String ma = JSON.readTree(ok.body()).get("data").get("maTep").asString();
		assertThat(
				this.jdbc.queryForObject("SELECT sha256 FROM tep_luu_tru WHERE ma_tep = ?", String.class, ma).strip())
			.isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(noiDung(19 * MB))));

		for (int dungLuong : new int[] { 21 * MB, 25 * MB }) {
			HttpResponse<String> kq = tai(cuDan, dungLuong);
			assertThat(kq.statusCode()).as("%d byte", dungLuong).isEqualTo(413);
			JsonNode body = JSON.readTree(kq.body());
			assertThat(body.get("errorCode").asString()).isEqualTo("PAYLOAD_TOO_LARGE");
		}
	}

	// covers: AC-5, AC-6: đủ 10 tệp thì 429 có vỏ bọc và không có tệp tạm multipart nào
	@Test
	void duMuoiTepNhan429TruocKhiDocBody() throws Exception {
		String cuDan = dangNhap("0900000007");
		for (int i = 0; i < 10; i++) {
			assertThat(tai(cuDan, 1024).statusCode()).isEqualTo(201);
		}
		Path tam = Path.of(System.getProperty("java.io.tmpdir"));
		List<Path> truoc = tepTrong(tam);

		HttpResponse<String> kq = tai(cuDan, 15 * MB);

		assertThat(kq.statusCode()).isEqualTo(429);
		JsonNode body = JSON.readTree(kq.body());
		assertThat(body.get("errorCode").asString()).isEqualTo("TEP_QUA_NHIEU_CHUA_GAN");
		assertThat(tepTrong(tam)).as("tệp tạm mới trong %s", tam).isEqualTo(truoc);
		// Nếu phần tep bị đọc trước bước đếm thì 25MB đã ra 413 (quá giới hạn multipart)
		// thay vì 429
		HttpResponse<String> lon = tai(cuDan, 25 * MB);
		assertThat(lon.statusCode()).isEqualTo(429);
		assertThat(JSON.readTree(lon.body()).get("errorCode").asString()).isEqualTo("TEP_QUA_NHIEU_CHUA_GAN");
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM tep_luu_tru WHERE muc_dich = 'Minh chứng sự cố' AND gan_luc IS NULL",
				Integer.class))
			.isEqualTo(10);
	}

	// covers: AC-5: quyền kiểm trước khi đọc body (nếu đọc trước thì 25MB ra 413)
	@Test
	void khongCoQuyenBiChanTruocKhiDocBody() throws Exception {
		HttpResponse<String> bql = tai(dangNhap("0900000002"), 25 * MB);
		assertThat(bql.statusCode()).isEqualTo(403);
		assertThat(JSON.readTree(bql.body()).get("errorCode").asString()).isEqualTo("FORBIDDEN");

		assertThat(tai(null, 25 * MB).statusCode()).isEqualTo(401);
	}

	private static List<Path> tepTrong(Path thuMuc) throws IOException {
		try (Stream<Path> tep = Files.list(thuMuc)) {
			return tep.filter(Files::isRegularFile).sorted().toList();
		}
	}

	private static byte[] noiDung(int dungLuong) {
		byte[] tep = Arrays.copyOf(MP4, dungLuong);
		for (int i = MP4.length; i < dungLuong; i++) {
			tep[i] = (byte) (i * 31);
		}
		return tep;
	}

	private HttpResponse<String> tai(String token, int dungLuong) throws IOException, InterruptedException {
		ByteArrayOutputStream body = new ByteArrayOutputStream(dungLuong + 256);
		body.write(("--" + BIEN + "\r\nContent-Disposition: form-data; name=\"tep\"; filename=\"a.mp4\"\r\n"
				+ "Content-Type: video/mp4\r\n\r\n")
			.getBytes(StandardCharsets.US_ASCII));
		body.write(noiDung(dungLuong));
		body.write(("\r\n--" + BIEN + "--\r\n").getBytes(StandardCharsets.US_ASCII));
		HttpRequest.Builder request = HttpRequest.newBuilder(uri(DUONG_DAN))
			.header("Content-Type", "multipart/form-data; boundary=" + BIEN)
			.header("X-Requested-With", "XMLHttpRequest")
			.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
		if (token != null) {
			request.header("Cookie", "access_token=" + token);
		}
		return this.http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
	}

	private String dangNhap(String taiKhoan) throws IOException, InterruptedException {
		String json = JSON.writeValueAsString(Map.of("taiKhoan", taiKhoan, "matKhau", AuthApi.MAT_KHAU_SEED));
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
