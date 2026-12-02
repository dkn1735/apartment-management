package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.Clock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaTinhPhiResponse;
import vn.edu.hust.chungcu.thongbaophi.repository.KhoaTinhPhiRepository;

/**
 * Chạy tính phí một kỳ (spec 0024, AC-1 tới AC-12). Thứ tự kiểm: 403, 400, 422 kỳ (cả ba
 * trước khi mở transaction), rồi trong transaction: khóa advisory là câu SQL đầu tiên,
 * đọc {@code bayGio} và dữ liệu nguồn, 422 thiếu giá, ghi theo lô, nhật ký. Lỗi khóa
 * ngoại của việc xóa bản nháp được đổi nghĩa bên ngoài transaction để rollback sạch.
 */
@Service
public class TinhPhiService {

	private final CuTruDinhDanhService dinhDanh;

	private final KhoaTinhPhiRepository khoa;

	private final DuLieuTinhPhi duLieu;

	private final GhiBanNhap ghiBanNhap;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	TinhPhiService(CuTruDinhDanhService dinhDanh, KhoaTinhPhiRepository khoa, DuLieuTinhPhi duLieu,
			GhiBanNhap ghiBanNhap, NhatKyService nhatKy, JsonMapper json, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.khoa = khoa;
		this.duLieu = duLieu;
		this.ghiBanNhap = ghiBanNhap;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	/**
	 * @param body body thô của request; chưa được đọc ở controller để giữ thứ tự 403
	 * trước 400
	 */
	public KetQuaTinhPhiResponse chay(PhamViTruyCap phamVi, byte[] body) {
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThongBaoPhiLoi::khongCoQuyen);
		ThoiDiem truoc = ThoiDiem.cua(this.clock);
		NhapLieuTinhPhi.Chay nhap = NhapLieuTinhPhi.chay(this.json, body, truoc.homNay());
		if (!nhap.ky().isBefore(truoc.kyHienTai())) {
			throw ThongBaoPhiLoi.kyChuaKetThuc(truoc.kyHienTai());
		}
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, maKeToan, nhap));
		}
		catch (DataIntegrityViolationException ex) {
			throw ThongBaoPhiLoi.dich(ex);
		}
	}

	private KetQuaTinhPhiResponse trongGiaoDich(PhamViTruyCap phamVi, String maKeToan, NhapLieuTinhPhi.Chay nhap) {
		this.khoa.khoaDocQuyen();
		ThoiDiem t = ThoiDiem.cua(this.clock);
		DuLieuTinhPhi.DuLieu du = this.duLieu.thu(nhap.ky(), phamVi.maToaNha());
		KeHoachTinhPhi.KetQua kehoach = KeHoachTinhPhi.lap(du.nguon());
		if (!kehoach.khoanThieuGia().isEmpty()) {
			throw ThongBaoPhiLoi.thieuBieuPhi(nhap.ky(), kehoach.khoanThieuGia());
		}
		String ky = nhap.ky().toString();
		GhiBanNhap.SoDem dem = this.ghiBanNhap.ghi(kehoach, du.thongBaoDangCo(), maKeToan, nhap.hanThanhToan(), ky,
				t.bayGio());
		int soBoQua = kehoach.canBoQua().size();
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THONGBAOPHI_TINH, phamVi.maNguoiDung(),
				DoiTuongTacDong.kyTinhPhi(ky), new ChiTietTinhPhi(ky, nhap.hanThanhToan().toString(), dem.soTao(),
						dem.soCapNhat(), dem.soXoa(), soBoQua, dem.tongTienPhaiThu().longValueExact())));
		return new KetQuaTinhPhiResponse(ky, nhap.hanThanhToan(), t.bayGio(), dem.soTao(), dem.soCapNhat(), dem.soXoa(),
				soBoQua, kehoach.soCoGhiChu(), dem.tongTienPhaiThu(), kehoach.canBoQua());
	}

}
