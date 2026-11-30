package vn.edu.hust.chungcu.common.tep;

import java.util.Arrays;
import java.util.Optional;

/**
 * Loại nội dung được nhận diện từ byte đầu tệp, không theo header hay đuôi tên client gửi
 * (spec 0021, AC-2).
 */
enum LoaiTep {

	JPEG("image/jpeg", "jpg"), PNG("image/png", "png"), WEBP("image/webp", "webp");

	/** Số byte đầu đủ để nhận diện mọi loại. */
	static final int SO_BYTE_NHAN_DANG = 12;

	private static final byte[] DAU_JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

	private static final byte[] DAU_PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };

	private static final byte[] DAU_RIFF = { 'R', 'I', 'F', 'F' };

	private static final byte[] DAU_WEBP = { 'W', 'E', 'B', 'P' };

	private final String loaiNoiDung;

	private final String duoi;

	LoaiTep(String loaiNoiDung, String duoi) {
		this.loaiNoiDung = loaiNoiDung;
		this.duoi = duoi;
	}

	String loaiNoiDung() {
		return this.loaiNoiDung;
	}

	String duoi() {
		return this.duoi;
	}

	static Optional<LoaiTep> tuByteDau(byte[] dau) {
		if (khop(dau, 0, DAU_JPEG)) {
			return Optional.of(JPEG);
		}
		if (khop(dau, 0, DAU_PNG)) {
			return Optional.of(PNG);
		}
		if (khop(dau, 0, DAU_RIFF) && khop(dau, 8, DAU_WEBP)) {
			return Optional.of(WEBP);
		}
		return Optional.empty();
	}

	static LoaiTep tuLoaiNoiDung(String loaiNoiDung) {
		return Arrays.stream(values())
			.filter(loai -> loai.loaiNoiDung.equals(loaiNoiDung))
			.findFirst()
			.orElseThrow(() -> new IllegalStateException("Loại nội dung lạ: " + loaiNoiDung));
	}

	private static boolean khop(byte[] dau, int tu, byte[] mau) {
		return dau.length >= tu + mau.length && Arrays.equals(dau, tu, tu + mau.length, mau, 0, mau.length);
	}

}
