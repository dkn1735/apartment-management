package vn.edu.hust.chungcu.hotro.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.common.tep.ThongTinTep;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.TepDinhKemPhieu;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroGhi;
import vn.edu.hust.chungcu.hotro.repository.TepPhieuHoTroQuery;
import vn.edu.hust.chungcu.hotro.repository.TepPhieuHoTroQuery.TepCuaPhieu;

/**
 * Gắn tệp đã tải vào phiếu mới và đọc tệp đính kèm của phiếu (spec 0039, AC-8, AC-10).
 * Mọi thông tin về tệp đi qua {@link TepService}; {@code hotro} không đọc bảng của kho.
 */
@Service
class TepDinhKemPhieuService {

	private static final String VAI_TRO_HIEN_TRANG = "Ảnh hiện trạng sự cố";

	private static final List<String> RANG_BUOC_NOI = List.of("fk_tdk_tep_luu_tru", "uq_tdk_tep_luu_tru");

	private final TepService tep;

	private final PhieuHoTroGhi ghi;

	private final TepPhieuHoTroQuery query;

	TepDinhKemPhieuService(TepService tep, PhieuHoTroGhi ghi, TepPhieuHoTroQuery query) {
		this.tep = tep;
		this.ghi = ghi;
		this.query = query;
	}

	/**
	 * Gắn theo thứ tự tăng dần của mã (mọi transaction khóa dòng cùng một thứ tự, không
	 * deadlock), gom mọi mã hỏng rồi mới báo; không mã nào hỏng thì nối theo thứ tự của
	 * mảng gốc. Gọi trong transaction tạo phiếu.
	 */
	void ganVaNoi(String maTicket, List<String> maTep, String maNguoiGoi) {
		if (maTep.isEmpty()) {
			return;
		}
		List<Integer> hong = new ArrayList<>();
		IntStream.range(0, maTep.size())
			.boxed()
			.sorted(Comparator.comparing(maTep::get))
			.filter(i -> !this.tep.ganNeuDuoc(maTep.get(i), MucDichTep.MINH_CHUNG_SU_CO, maNguoiGoi))
			.forEach(hong::add);
		if (!hong.isEmpty()) {
			hong.sort(Comparator.naturalOrder());
			throw PhieuHoTroLoi.tepKhongGanDuoc(hong);
		}
		try {
			maTep.forEach(ma -> this.ghi.themTepDinhKem(maTicket, ma, VAI_TRO_HIEN_TRANG));
		}
		catch (DataIntegrityViolationException ex) {
			if (LoiCoSoDuLieu.tenRangBuoc(ex).filter(RANG_BUOC_NOI::contains).isPresent()) {
				throw PhieuHoTroLoi.tepKhongGanDuoc(List.of());
			}
			throw ex;
		}
	}

	/** Thêm {@code tepDinhKem} vào chi tiết phiếu, đúng thứ tự cư dân chọn (AC-10). */
	ChiTietPhieuHoTro kemTep(ChiTietPhieuHoTro chiTiet) {
		List<TepCuaPhieu> dong = this.query.cuaPhieu(chiTiet.maTicket());
		if (dong.isEmpty()) {
			return chiTiet;
		}
		Map<String, ThongTinTep> thongTin = this.tep.thongTin(dong.stream().map(TepCuaPhieu::maTepLuuTru).toList());
		return chiTiet.voiTepDinhKem(dong.stream().map(d -> {
			ThongTinTep t = thongTin.get(d.maTepLuuTru());
			if (t == null) {
				throw new IllegalStateException("Tệp đính kèm trỏ tới tệp không có: " + d.maTep());
			}
			return new TepDinhKemPhieu(d.maTep(), t.tenGoc(), t.loaiNoiDung(), t.dungLuongByte());
		}).toList());
	}

}
