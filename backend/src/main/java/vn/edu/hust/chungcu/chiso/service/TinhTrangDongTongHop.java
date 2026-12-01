package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;

/** Tình trạng, lượng và nhãn tính lại của một dòng (spec 0020, AC-4). Hàm thuần. */
final class TinhTrangDongTongHop {

	record KetQua(String tinhTrang, BigDecimal luongTieuThu, boolean coTheTinhLai) {
	}

	private TinhTrangDongTongHop() {
	}

	static KetQua cua(List<DoanTieuThu> doan) {
		BigDecimal luong = doan.stream()
			.filter(TinhTrangDongTongHop::hopLe)
			.map(DoanTieuThu::luongTieuThu)
			.reduce(BigDecimal.ZERO, BigDecimal::add);
		boolean coTheTinhLai = doan.stream().anyMatch(d -> hopLe(d) && d.kyChoTinhLai() != null);
		return new KetQua(tinhTrang(doan), luong, coTheTinhLai);
	}

	private static String tinhTrang(List<DoanTieuThu> doan) {
		Set<String> daDuocBao = doan.stream()
			.filter(d -> GiaTriTongHop.DOAN_NGUNG.equals(d.nguon()) && hopLe(d))
			.map(DoanTieuThu::maDongHo)
			.collect(Collectors.toSet());
		// Bản ghi lỗi của đồng hồ có đoạn ngừng hợp lệ không tính: đoạn ngừng đã bao
		// lượng
		Set<String> co = doan.stream()
			.filter(d -> !(GiaTriTongHop.BAN_GHI.equals(d.nguon()) && GiaTriTongHop.KHONG_GHI_DUOC.equals(d.tinhTrang())
					&& daDuocBao.contains(d.maDongHo())))
			.map(d -> GiaTriTongHop.KHONG_DOC_DUOC.equals(d.tinhTrang()) ? GiaTriTongHop.KHONG_GHI_DUOC : d.tinhTrang())
			.collect(Collectors.toSet());
		return GiaTriTongHop.TINH_TRANG_DONG.stream().filter(co::contains).findFirst().orElse(GiaTriTongHop.DU_SO);
	}

	private static boolean hopLe(DoanTieuThu doan) {
		return GiaTriTongHop.HOP_LE.equals(doan.tinhTrang());
	}

}
