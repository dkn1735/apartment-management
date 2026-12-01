package vn.edu.hust.chungcu.common.tep;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Đếm byte và tính SHA-256 khi luồng được đọc; vượt giới hạn thì ném 413 ngay (spec 0021,
 * AC-2, AC-3).
 */
final class DemVaBam extends FilterInputStream {

	private final MessageDigest sha256 = sha256Moi();

	private final long gioiHan;

	private long soByte;

	DemVaBam(InputStream in, long gioiHan) {
		super(in);
		this.gioiHan = gioiHan;
	}

	@Override
	public int read() throws IOException {
		int b = super.read();
		if (b >= 0) {
			this.sha256.update((byte) b);
			them(1);
		}
		return b;
	}

	@Override
	public int read(byte[] dem, int tu, int dai) throws IOException {
		int n = super.read(dem, tu, dai);
		if (n > 0) {
			this.sha256.update(dem, tu, n);
			them(n);
		}
		return n;
	}

	/** Không cho bỏ qua byte, nếu không số đếm và mã băm sẽ sai. */
	@Override
	public long skip(long n) {
		return 0;
	}

	@Override
	public boolean markSupported() {
		return false;
	}

	long soByte() {
		return this.soByte;
	}

	/** Gọi một lần, sau khi đã đọc hết luồng. */
	String maBam() {
		return HexFormat.of().formatHex(this.sha256.digest());
	}

	private void them(int n) {
		this.soByte += n;
		if (this.soByte > this.gioiHan) {
			throw TepLoi.quaLon();
		}
	}

	private static MessageDigest sha256Moi() {
		try {
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
