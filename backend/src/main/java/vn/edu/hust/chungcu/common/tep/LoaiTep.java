package vn.edu.hust.chungcu.common.tep;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Loại nội dung được nhận diện từ byte đầu tệp, không theo header hay đuôi tên client gửi
 * (spec 0021, AC-2; video theo spec 0039, AC-2).
 */
enum LoaiTep {

	JPEG("image/jpeg", "jpg"), PNG("image/png", "png"), WEBP("image/webp", "webp"), MP4("video/mp4", "mp4"),
	MOV("video/quicktime", "mov");

	/** Số byte đầu đủ để nhận diện mọi loại. */
	static final int SO_BYTE_NHAN_DANG = 12;

	private static final byte[] DAU_JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

	private static final byte[] DAU_PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n' };

	private static final byte[] DAU_RIFF = { 'R', 'I', 'F', 'F' };

	private static final byte[] DAU_WEBP = { 'W', 'E', 'B', 'P' };

	private static final byte[] DAU_FTYP = { 'f', 't', 'y', 'p' };

	private static final byte[] BRAND_MOV = { 'q', 't', ' ', ' ' };

	/** Major brand của MP4; brand khác (heic, mif1, avif, 3gp4...) không được nhận. */
	private static final List<byte[]> BRAND_MP4 = Stream
		.of("isom", "iso2", "iso4", "iso5", "iso6", "mp41", "mp42", "avc1", "M4V ", "dash")
		.map(brand -> brand.getBytes(StandardCharsets.US_ASCII))
		.toList();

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
		if (khop(dau, 4, DAU_FTYP)) {
			return tuBrand(dau);
		}
		return Optional.empty();
	}

	/** Byte 8 tới 11 của hộp {@code ftyp} là major brand (spec 0039, AC-2). */
	private static Optional<LoaiTep> tuBrand(byte[] dau) {
		if (khop(dau, 8, BRAND_MOV)) {
			return Optional.of(MOV);
		}
		return BRAND_MP4.stream().anyMatch(brand -> khop(dau, 8, brand)) ? Optional.of(MP4) : Optional.empty();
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
