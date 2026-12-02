package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiGhi;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;

/**
 * Ghi kết quả kế hoạch xuống DB theo lô (spec 0024, AC-2, AC-3, AC-10, AC-13). Thứ tự ghi
 * giữ khóa chính của {@code doan_tinh_phi}: xóa bản nháp không còn đúng, xóa dòng và đoạn
 * cũ của bản nháp được giữ, rồi mới chèn lại.
 */
@Component
class GhiBanNhap {

	/** Số đếm của một lần ghi. */
	record SoDem(int soTao, int soCapNhat, int soXoa, BigDecimal tongTienPhaiThu) {
	}

	private final ThongBaoPhiGhi ghi;

	GhiBanNhap(ThongBaoPhiGhi ghi) {
		this.ghi = ghi;
	}

	SoDem ghi(KeHoachTinhPhi.KetQua kehoach, List<ThongBaoPhiQuery.TheoKy> dangCo, String maKeToan, LocalDate han,
			String ky, Instant luc) {
		Map<String, String> banNhapDangCo = new HashMap<>();
		dangCo.stream()
			.filter(t -> GiaTriTinhPhi.BAN_NHAP.equals(t.trangThaiPhatHanh()))
			.forEach(t -> banNhapDangCo.put(t.maCanHo(), t.maThongBaoPhi()));
		Set<String> canDuocTinh = kehoach.banNhap()
			.stream()
			.map(KeHoachTinhPhi.BanNhap::maCanHo)
			.collect(Collectors.toSet());
		List<String> xoa = banNhapDangCo.entrySet()
			.stream()
			.filter(e -> !canDuocTinh.contains(e.getKey()))
			.map(Map.Entry::getValue)
			.toList();
		List<KeHoachTinhPhi.BanNhap> capNhat = kehoach.banNhap()
			.stream()
			.filter(b -> banNhapDangCo.containsKey(b.maCanHo()))
			.toList();
		List<KeHoachTinhPhi.BanNhap> tao = kehoach.banNhap()
			.stream()
			.filter(b -> !banNhapDangCo.containsKey(b.maCanHo()))
			.toList();
		this.ghi.xoa(xoa);
		this.ghi.xoaChiTiet(capNhat.stream().map(b -> banNhapDangCo.get(b.maCanHo())).toList());
		this.ghi.capNhat(
				capNhat.stream().map(b -> new ThongBaoPhiGhi.Tien(banNhapDangCo.get(b.maCanHo()), b.tong())).toList(),
				maKeToan, han, luc);
		Map<String, String> moi = this.ghi
			.tao(tao.stream().map(b -> new ThongBaoPhiGhi.Moi(b.maCanHo(), b.tong())).toList(), maKeToan, han, ky, luc);
		Map<String, String> maTheoCan = new HashMap<>(moi);
		banNhapDangCo.forEach(maTheoCan::putIfAbsent);
		List<ThongBaoPhiGhi.Dong> dong = new ArrayList<>();
		List<ThongBaoPhiGhi.Doan> doan = new ArrayList<>();
		for (KeHoachTinhPhi.BanNhap b : kehoach.banNhap()) {
			String ma = maTheoCan.get(b.maCanHo());
			b.dong()
				.forEach(d -> dong.add(new ThongBaoPhiGhi.Dong(ma, d.maBieuPhi(), d.tenKhoanMuc(), d.soLuong(),
						d.donGia(), d.thanhTien(), d.khoan().name(), d.bac(), d.thuTu(), d.ghiChu())));
			b.doan()
				.forEach(d -> doan.add(new ThongBaoPhiGhi.Doan(d.maDongHo(), d.nguon(), ma, d.maBanGhi(), d.luong())));
		}
		this.ghi.themDong(dong);
		this.ghi.themDoan(doan, ky);
		BigDecimal tong = kehoach.banNhap()
			.stream()
			.map(KeHoachTinhPhi.BanNhap::tong)
			.reduce(BigDecimal.ZERO, BigDecimal::add);
		return new SoDem(tao.size(), capNhat.size(), xoa.size(), tong);
	}

}
