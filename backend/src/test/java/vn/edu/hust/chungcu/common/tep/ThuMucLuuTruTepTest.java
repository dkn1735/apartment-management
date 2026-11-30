package vn.edu.hust.chungcu.common.tep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Lưu tệp trên đĩa (spec 0021, AC-2, AC-10). */
class ThuMucLuuTruTepTest {

	@TempDir
	Path thuMuc;

	// covers: AC-2
	@Test
	void ghiDocXoaDuoiThuMucGoc() throws Exception {
		ThuMucLuuTruTep luuTru = new ThuMucLuuTruTep(this.thuMuc.resolve("chua-co"));

		luuTru.ghi("2026/11/a", new ByteArrayInputStream(new byte[] { 1, 2 }));

		try (InputStream in = luuTru.doc("2026/11/a")) {
			assertThat(in.readAllBytes()).containsExactly(1, 2);
		}
		luuTru.xoa("2026/11/a");
		luuTru.xoa("2026/11/a");
		assertThat(soTep()).isZero();
	}

	// covers: AC-2
	@Test
	void khoaRaNgoaiThuMucGocBiTuChoi() {
		ThuMucLuuTruTep luuTru = new ThuMucLuuTruTep(this.thuMuc);

		for (String khoa : new String[] { "../ngoai", "a/../../ngoai", "" }) {
			assertThatThrownBy(() -> luuTru.doc(khoa)).isInstanceOf(IllegalArgumentException.class);
		}
	}

	// covers: AC-3
	@Test
	void luongLoiGiuaChungKhongDeLaiTepTam() throws Exception {
		ThuMucLuuTruTep luuTru = new ThuMucLuuTruTep(this.thuMuc);
		InputStream hong = new InputStream() {
			private int conLai = 100;

			@Override
			public int read() throws IOException {
				if (this.conLai-- > 0) {
					return 1;
				}
				throw new IOException("đứt");
			}
		};

		assertThatThrownBy(() -> luuTru.ghi("2026/11/a", new DemVaBam(hong, 1000))).isInstanceOf(IOException.class);
		assertThatThrownBy(() -> luuTru.ghi("2026/11/b", new DemVaBam(new ByteArrayInputStream(new byte[20]), 10)))
			.hasMessage("Tệp quá lớn so với giới hạn cho phép.");

		assertThat(soTep()).isZero();
	}

	// covers: AC-10
	@Test
	void khongGhiDuocThiDungKhoiDong() throws Exception {
		// Một tệp thường đứng ở chỗ thư mục: hỏng trên cả Windows lẫn Linux
		Path tep = Files.createFile(this.thuMuc.resolve("la-tep"));

		assertThatThrownBy(() -> new ThuMucLuuTruTep(tep)).isInstanceOf(IllegalStateException.class)
			.hasMessage("Không ghi được vào APP_TEP_THU_MUC (" + tep.toAbsolutePath().normalize() + ")");
	}

	private long soTep() throws IOException {
		try (Stream<Path> duong = Files.walk(this.thuMuc)) {
			return duong.filter(Files::isRegularFile).count();
		}
	}

}
