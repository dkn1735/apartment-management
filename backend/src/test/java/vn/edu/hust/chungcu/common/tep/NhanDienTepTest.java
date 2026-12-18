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

	// covers: spec 0039 AC-2
	@Test
	void nhanDienVideoTheoMajorBrand() {
		assertThat(LoaiTep.tuByteDau(ftyp("qt  "))).contains(LoaiTep.MOV);
		for (String brand : new String[] { "isom", "iso2", "iso4", "iso5", "iso6", "mp41", "mp42", "avc1", "M4V ",
				"dash" }) {
			assertThat(LoaiTep.tuByteDau(ftyp(brand))).as(brand).contains(LoaiTep.MP4);
		}
		// HEIC, AVIF, 3GP cũng mở đầu bằng ftyp nhưng không phải video được nhận
		for (String brand : new String[] { "heic", "mif1", "avif", "3gp4", "    " }) {
			assertThat(LoaiTep.tuByteDau(ftyp(brand))).as(brand).isEmpty();
		}
		assertThat(LoaiTep.tuByteDau(ascii("\0\0\0\u0018ftyp"))).isEmpty();
		assertThat(LoaiTep.tuByteDau(ascii("\0\0\0\u0018free" + "isom"))).isEmpty();
	}

	// covers: spec 0039 AC-3
	@Test
	void mucDichMinhChungNhanVideoCoGioiHanChuaGan() {
		assertThat(MucDichTep.MINH_CHUNG_SU_CO.nhan(LoaiTep.MP4)).isTrue();
		assertThat(MucDichTep.MINH_CHUNG_SU_CO.gioiHanByte()).isEqualTo(20_971_520L);
		assertThat(MucDichTep.MINH_CHUNG_SU_CO.toiDaChuaGan()).isEqualTo(10);
		assertThat(MucDichTep.ANH_CHI_SO.nhan(LoaiTep.MOV)).isFalse();
		assertThat(MucDichTep.ANH_CHI_SO.toiDaChuaGan()).isZero();
		assertThat(MucDichTep.ANH_CHI_SO.cauSaiLoai()).isEqualTo("Chỉ nhận ảnh JPEG, PNG hoặc WebP.");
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

	private static byte[] ftyp(String brand) {
		return ascii("\0\0\0\u0018ftyp" + brand);
	}

	private static byte[] ascii(String chuoi) {
		return chuoi.getBytes(StandardCharsets.US_ASCII);
	}

}
