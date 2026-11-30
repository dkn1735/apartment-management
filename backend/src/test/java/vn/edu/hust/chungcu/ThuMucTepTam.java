package vn.edu.hust.chungcu;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Thư mục tạm thay cho {@code app.tep.thu-muc} trong mọi Spring context test (spec 0021,
 * AC-10), để test không ghi vào repo.
 */
final class ThuMucTepTam {

	private static final Path THU_MUC = tao();

	private ThuMucTepTam() {
	}

	static String duongDan() {
		return THU_MUC.toString();
	}

	private static Path tao() {
		try {
			return Files.createTempDirectory("chungcu-tep-");
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

}
