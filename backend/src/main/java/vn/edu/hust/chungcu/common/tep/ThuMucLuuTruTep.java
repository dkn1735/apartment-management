package vn.edu.hust.chungcu.common.tep;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Lưu tệp trong thư mục {@code app.tep.thu-muc} (spec 0021, AC-2, AC-10). Thư mục được
 * tạo và kiểm ghi được lúc khởi động.
 */
@Component
class ThuMucLuuTruTep implements LuuTruTep {

	private final Path goc;

	@Autowired
	ThuMucLuuTruTep(AppProperties properties) {
		this(Path.of(properties.tep().thuMuc()));
	}

	ThuMucLuuTruTep(Path thuMuc) {
		this.goc = thuMuc.toAbsolutePath().normalize();
		kiemGhiDuoc();
	}

	@Override
	public void ghi(String khoa, InputStream noiDung) throws IOException {
		Path dich = duongDan(khoa);
		Files.createDirectories(dich.getParent());
		// Ghi tệp tạm cùng thư mục rồi đổi tên, để không bao giờ thấy tệp ghi dở
		Path tam = Files.createTempFile(dich.getParent(), ".tam-", null);
		try {
			Files.copy(noiDung, tam, StandardCopyOption.REPLACE_EXISTING);
			Files.move(tam, dich, StandardCopyOption.ATOMIC_MOVE);
		}
		finally {
			Files.deleteIfExists(tam);
		}
	}

	@Override
	public InputStream doc(String khoa) throws IOException {
		return Files.newInputStream(duongDan(khoa));
	}

	@Override
	public void xoa(String khoa) throws IOException {
		Files.deleteIfExists(duongDan(khoa));
	}

	private Path duongDan(String khoa) {
		Path duong = this.goc.resolve(khoa).normalize();
		if (!duong.startsWith(this.goc) || duong.equals(this.goc)) {
			throw new IllegalArgumentException("Khóa lưu trữ ra ngoài thư mục gốc");
		}
		return duong;
	}

	private void kiemGhiDuoc() {
		try {
			Files.createDirectories(this.goc);
			Files.delete(Files.createTempFile(this.goc, ".thu-", null));
		}
		catch (IOException ex) {
			throw new IllegalStateException("Không ghi được vào APP_TEP_THU_MUC (" + this.goc + ")", ex);
		}
	}

}
