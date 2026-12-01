package vn.edu.hust.chungcu.common.tep;

import java.io.IOException;
import java.io.InputStream;

/**
 * Nơi giữ nội dung tệp theo khóa do server sinh (spec 0021). Thông tin về tệp nằm trong
 * database.
 */
interface LuuTruTep {

	/**
	 * Ghi hết luồng vào khóa; đọc hoặc ghi lỗi thì không để lại gì. Lỗi do luồng ném ra
	 * được giữ nguyên.
	 */
	void ghi(String khoa, InputStream noiDung) throws IOException;

	/** Người gọi đóng luồng. */
	InputStream doc(String khoa) throws IOException;

	/** Khóa không còn thì bỏ qua. */
	void xoa(String khoa) throws IOException;

}
