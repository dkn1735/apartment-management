package vn.edu.hust.chungcu.common.tep;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Nhận diện loại từ byte đầu và làm sạch tên gốc (spec 0021, AC-2). */
class NhanDienTepTest {

	// covers: AC-2
	@Test
	void nhanDienTuByteDau() {
		assertThat(LoaiTep.tuByteDau(new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF })).contains(LoaiTep.JPEG);
		assertThat(LoaiTep.tuByteDau(ascii("RIFF1234WEBP"))).contains(LoaiTep.WEBP);
		assertThat(LoaiTep.tuByteDau(ascii("RIFF1234WAVE"))).isEmpty();
		assertThat(LoaiTep.tuByteDau(ascii("GIF89a"))).isEmpty();
		assertThat(LoaiTep.tuByteDau(new byte[] { (byte) 0xFF, (byte) 0xD8 })).isEmpty();
	}

	// covers: AC-2
	@Test
	void lamSachTenGoc() {
		assertThat(TenGoc.lamSach("../../etc/passwd")).isEqualTo("passwd");
		assertThat(TenGoc.lamSach("C:\\anh\\dong ho.jpg")).isEqualTo("dong ho.jpg");
		assertThat(TenGoc.lamSach("a\u0000\r\nb.jpg")).isEqualTo("ab.jpg");
		// Dạng tổ hợp được ghép thành NFC
		assertThat(TenGoc.lamSach("a\u0301.jpg")).isEqualTo("\u00e1.jpg");
		assertThat(TenGoc.lamSach("x".repeat(300))).hasSize(255);
		assertThat(TenGoc.lamSach("thu-muc/")).isNull();
		assertThat(TenGoc.lamSach("  ")).isNull();
		assertThat(TenGoc.lamSach(null)).isNull();
	}

	private static byte[] ascii(String chuoi) {
		return chuoi.getBytes(StandardCharsets.US_ASCII);
	}

}
