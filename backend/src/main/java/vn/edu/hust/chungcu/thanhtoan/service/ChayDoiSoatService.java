package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaChayDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Chạy đối soát: phân loại mọi giao dịch chờ khớp bộ lọc theo dư nợ hiện tại, không đổi
 * tiền và không khóa dòng thông báo (spec 0027, AC-6, AC-7). Xác nhận luôn phân loại lại
 * dưới khóa nên kết quả hơi cũ ở đây không gây hại.
 */
@Service
public class ChayDoiSoatService {

	private static final String[] CHO = { "Đang xác minh" };

	private static final String[] RONG = {};

	private final CuTruDinhDanhService dinhDanh;

	private final GiaoDichQuery query;

	private final GiaoDichGhi ghi;

	private final CongNoThongBaoPhiService congNo;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	ChayDoiSoatService(CuTruDinhDanhService dinhDanh, GiaoDichQuery query, GiaoDichGhi ghi,
			CongNoThongBaoPhiService congNo, NhatKyService nhatKy, JsonMapper json, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.query = query;
		this.ghi = ghi;
		this.congNo = congNo;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public KetQuaChayDoiSoat chay(PhamViTruyCap phamVi, byte[] body) {
		NhapLieuThanhToan.BoLocChay loc = NhapLieuThanhToan.chay(this.json, body);
		this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThanhToanLoi::khongCoQuyen);
		return this.giaoDich.execute(status -> trongGiaoDich(phamVi, loc));
	}

	private KetQuaChayDoiSoat trongGiaoDich(PhamViTruyCap phamVi, NhapLieuThanhToan.BoLocChay loc) {
		ThoiDiem t = ThoiDiem.cua(this.clock);
		List<GiaoDichQuery.Dong> cho = this.query.tatCa(new GiaoDichQuery.DieuKien(CHO, RONG, RONG, loc.kyTinhPhi(),
				loc.maToaNha(), null, loc.soPhieu(), null, null));
		Map<String, CongNo> congNoTheoMa = this.congNo
			.doc(cho.stream().map(GiaoDichQuery.Dong::maThongBaoPhi).filter(m -> m != null).distinct().toList(),
					t.homNay())
			.stream()
			.collect(Collectors.toMap(CongNo::maThongBaoPhi, c -> c));
		String[] ma = cho.stream().map(GiaoDichQuery.Dong::maGiaoDich).toArray(String[]::new);
		String[] ketQua = cho.stream()
			.map(d -> PhanLoaiGiaoDich.cua(congNoTheoMa.get(d.maThongBaoPhi()), d.soTien()))
			.toArray(String[]::new);
		Map<String, Integer> dem = new HashMap<>(this.ghi.ghiPhanLoai(ma, ketQua, t.bayGio()));
		int khop = dem.getOrDefault(PhanLoaiGiaoDich.KHOP, 0);
		int chenhLech = dem.getOrDefault(PhanLoaiGiaoDich.CHENH_LECH, 0);
		int khongTimThay = dem.getOrDefault(PhanLoaiGiaoDich.KHONG_TIM_THAY, 0);
		int tong = khop + chenhLech + khongTimThay;
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THANHTOAN_CHAY_DOI_SOAT, phamVi.maNguoiDung(),
				new DoiTuongTacDong("DoiSoat", null), new ChiTietNhatKyThanhToan.ChayDoiSoat(loc.kyTinhPhi(),
						loc.maToaNha(), loc.soPhieu(), tong, khop, chenhLech, khongTimThay)));
		return new KetQuaChayDoiSoat(tong, khop, chenhLech, khongTimThay, t.bayGio());
	}

}
