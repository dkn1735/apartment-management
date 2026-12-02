package vn.edu.hust.chungcu.bieuphi.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Chi tiết nhật ký của ban hành và hủy biểu phí (spec 0023, AC-11). Chỉ trường nghiệp vụ,
 * không có dữ liệu cá nhân; trường {@code null} ẩn khỏi JSON.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietBieuPhi(String khoan, String thangHieuLuc, Long donGia, List<Bac> bacGia, String canCu,
		String lyDo) implements ChiTietNhatKy {

	/** Một bậc đã ghi; {@code denMuc} null ở bậc cuối. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Bac(Integer denMuc, long donGia) {
	}

	static ChiTietBieuPhi banHanh(NhapLieuBieuPhi.BanHanh nhap) {
		List<Bac> bac = nhap.bac().isEmpty() ? null
				: nhap.bac().stream().map(b -> new Bac(b.denMuc(), b.donGia())).toList();
		return new ChiTietBieuPhi(nhap.khoan().name(), nhap.thang().toString(), nhap.donGia(), bac, nhap.canCu(), null);
	}

	static ChiTietBieuPhi huy(String khoan, String thangHieuLuc, String lyDo) {
		return new ChiTietBieuPhi(khoan, thangHieuLuc, null, null, null, lyDo);
	}

}
