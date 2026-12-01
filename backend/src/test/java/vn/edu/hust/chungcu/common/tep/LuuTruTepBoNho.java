package vn.edu.hust.chungcu.common.tep;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bản trong bộ nhớ cho unit test (spec 0021, Phân chia trách nhiệm). */
class LuuTruTepBoNho implements LuuTruTep {

	final Map<String, byte[]> tep = new LinkedHashMap<>();

	IOException loiGhi;

	/** Mọi khóa đã được yêu cầu xóa. */
	final List<String> daXoa = new ArrayList<>();

	/** Khóa nào có ở đây thì xóa bị lỗi. */
	final Map<String, IOException> loiXoa = new LinkedHashMap<>();

	@Override
	public void ghi(String khoa, InputStream noiDung) throws IOException {
		if (this.loiGhi != null) {
			throw this.loiGhi;
		}
		this.tep.put(khoa, noiDung.readAllBytes());
	}

	@Override
	public InputStream doc(String khoa) throws IOException {
		byte[] noiDung = this.tep.get(khoa);
		if (noiDung == null) {
			throw new NoSuchFileException(khoa);
		}
		return new ByteArrayInputStream(noiDung);
	}

	@Override
	public void xoa(String khoa) throws IOException {
		this.daXoa.add(khoa);
		if (this.loiXoa.containsKey(khoa)) {
			throw this.loiXoa.get(khoa);
		}
		this.tep.remove(khoa);
	}

}
