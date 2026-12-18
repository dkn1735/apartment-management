package vn.edu.hust.chungcu.common.tep;

import java.util.EnumSet;
import java.util.Set;

/**
 * Mục đích của tệp: giá trị cột {@code muc_dich}, loại và dung lượng được nhận, số tệp
 * chưa gắn tối đa mỗi người (spec 0021, 0039). Thêm mục đích thì thêm giá trị vào
 * {@code chk_tlt_muc_dich} bằng migration mới.
 */
public enum MucDichTep {

	ANH_CHI_SO("Ảnh chỉ số", EnumSet.of(LoaiTep.JPEG, LoaiTep.PNG, LoaiTep.WEBP), 10L * 1024 * 1024, 0,
			"Chỉ nhận ảnh JPEG, PNG hoặc WebP."),

	MINH_CHUNG_SU_CO("Minh chứng sự cố", EnumSet.of(LoaiTep.JPEG, LoaiTep.PNG, LoaiTep.WEBP, LoaiTep.MP4, LoaiTep.MOV),
			20L * 1024 * 1024, 10, "Chỉ nhận ảnh JPEG, PNG, WebP hoặc video MP4, MOV.");

	private final String giaTri;

	private final Set<LoaiTep> loaiDuocNhan;

	private final long gioiHanByte;

	private final int toiDaChuaGan;

	private final String cauSaiLoai;

	MucDichTep(String giaTri, Set<LoaiTep> loaiDuocNhan, long gioiHanByte, int toiDaChuaGan, String cauSaiLoai) {
		this.giaTri = giaTri;
		this.loaiDuocNhan = loaiDuocNhan;
		this.gioiHanByte = gioiHanByte;
		this.toiDaChuaGan = toiDaChuaGan;
		this.cauSaiLoai = cauSaiLoai;
	}

	String giaTri() {
		return this.giaTri;
	}

	boolean nhan(LoaiTep loai) {
		return this.loaiDuocNhan.contains(loai);
	}

	long gioiHanByte() {
		return this.gioiHanByte;
	}

	/** Số tệp chưa gắn tối đa mỗi người; 0 là không giới hạn. */
	int toiDaChuaGan() {
		return this.toiDaChuaGan;
	}

	String cauSaiLoai() {
		return this.cauSaiLoai;
	}

}
