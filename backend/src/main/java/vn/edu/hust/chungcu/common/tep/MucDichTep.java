package vn.edu.hust.chungcu.common.tep;

import java.util.EnumSet;
import java.util.Set;

/**
 * Mục đích của tệp: giá trị cột {@code muc_dich}, loại và dung lượng được nhận (spec
 * 0021). Thêm mục đích thì thêm giá trị vào {@code chk_tlt_muc_dich} bằng migration mới.
 */
public enum MucDichTep {

	ANH_CHI_SO("Ảnh chỉ số", EnumSet.of(LoaiTep.JPEG, LoaiTep.PNG, LoaiTep.WEBP), 10L * 1024 * 1024);

	private final String giaTri;

	private final Set<LoaiTep> loaiDuocNhan;

	private final long gioiHanByte;

	MucDichTep(String giaTri, Set<LoaiTep> loaiDuocNhan, long gioiHanByte) {
		this.giaTri = giaTri;
		this.loaiDuocNhan = loaiDuocNhan;
		this.gioiHanByte = gioiHanByte;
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

}
