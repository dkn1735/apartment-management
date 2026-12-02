package vn.edu.hust.chungcu.bieuphi.service;

import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.repository.BacGiaDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiGhi;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiQuery;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Ban hành một phiên bản biểu phí (spec 0023, AC-5, AC-7). Thứ tự: 403, 400, 422, 409.
 * Lỗi UNIQUE của hai request chạy đua được đổi nghĩa bên ngoài transaction để rollback
 * sạch, kể cả các dòng bậc đã chèn.
 */
@Service
public class BanHanhBieuPhiService {

	private final CuTruDinhDanhService dinhDanh;

	private final BieuPhiQuery query;

	private final BieuPhiGhi ghi;

	private final HienThiBieuPhi hienThi;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	BanHanhBieuPhiService(CuTruDinhDanhService dinhDanh, BieuPhiQuery query, BieuPhiGhi ghi, HienThiBieuPhi hienThi,
			NhatKyService nhatKy, JsonMapper json, Clock clock, PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.query = query;
		this.ghi = ghi;
		this.hienThi = hienThi;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	/**
	 * @param body body thô của request; chưa được đọc ở controller để giữ thứ tự 403
	 * trước 400
	 */
	public PhienBanBieuPhiResponse banHanh(PhamViTruyCap phamVi, byte[] body) {
		AtomicReference<YearMonth> thangDangGhi = new AtomicReference<>();
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, body, thangDangGhi));
		}
		catch (DataIntegrityViolationException ex) {
			throw BieuPhiLoi.dich(ex, thangDangGhi.get());
		}
	}

	private PhienBanBieuPhiResponse trongGiaoDich(PhamViTruyCap phamVi, byte[] body,
			AtomicReference<YearMonth> thangDangGhi) {
		ThoiDiem t = ThoiDiem.cua(this.clock);
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(BieuPhiLoi::khongCoQuyen);
		NhapLieuBieuPhi.BanHanh nhap = NhapLieuBieuPhi.banHanh(NhapLieuBieuPhi.docObject(this.json, body),
				t.thangHienTai());
		thangDangGhi.set(nhap.thang());
		if (nhap.thang().isBefore(t.thangHienTai())) {
			throw BieuPhiLoi.thangDaQua(t.thangHienTai());
		}
		if (this.query.daCoBanHanh(nhap.khoan(), nhap.thang().atDay(1))) {
			throw BieuPhiLoi.trungThang(nhap.thang());
		}
		String ma = this.ghi.them(
				new BieuPhiGhi.Moi(nhap.khoan(), nhap.thang().atDay(1), nhap.donGia(), nhap.canCu(), maKeToan),
				t.bayGio());
		List<BacGiaDong> bac = new ArrayList<>();
		for (int i = 0; i < nhap.bac().size(); i++) {
			NhapLieuBacGia.Bac b = nhap.bac().get(i);
			this.ghi.themBac(ma, i + 1, b.denMuc(), b.donGia());
			bac.add(new BacGiaDong(ma, i + 1, b.denMuc(), b.donGia()));
		}
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.BIEUPHI_BAN_HANH, phamVi.maNguoiDung(),
				DoiTuongTacDong.bieuPhi(ma), ChiTietBieuPhi.banHanh(nhap)));
		BieuPhiDong moi = new BieuPhiDong(ma, nhap.khoan().loaiDichVu(), nhap.khoan().loaiPhuongTien(),
				nhap.khoan().tenKhoan(), nhap.khoan().donViTinh(), nhap.thang().atDay(1), nhap.donGia(), nhap.canCu(),
				BieuPhiDong.DA_BAN_HANH, t.bayGio(), maKeToan, null, null, null);
		Set<String> maDang = nhap.thang().equals(t.thangHienTai()) ? Set.of(ma) : Set.of();
		return this.hienThi.dung(moi, bac, this.hienThi.nguCanh(phamVi, t, maDang, List.of(moi)));
	}

}
