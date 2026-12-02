package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.XacMinhNgoaiLeRequest;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoGhi;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** BQL duyệt hoặc từ chối một bản ghi chờ xác minh (spec 0019, AC-6 đến AC-9). */
@Service
public class XacMinhNgoaiLeService {

	/** Kết quả của việc duyệt: lượng của bản ghi và các bản ghi đã đổi mốc. */
	private record DaDuyet(BigDecimal luongTieuThu, List<DayChuyenKyTruoc.ThayDoi> thayDoi) {
	}

	private final NguoiGhiChiSo nguoiGhi;

	private final KhoaTinhPhi khoaTinhPhi;

	private final KhoaDongHo khoaDongHo;

	private final BanGhiChiSoQuery query;

	private final BanGhiChiSoGhi ghi;

	private final HienThiBanGhi hienThi;

	private final NhatKyService nhatKy;

	XacMinhNgoaiLeService(NguoiGhiChiSo nguoiGhi, KhoaTinhPhi khoaTinhPhi, KhoaDongHo khoaDongHo,
			BanGhiChiSoQuery query, BanGhiChiSoGhi ghi, HienThiBanGhi hienThi, NhatKyService nhatKy) {
		this.nguoiGhi = nguoiGhi;
		this.khoaTinhPhi = khoaTinhPhi;
		this.khoaDongHo = khoaDongHo;
		this.query = query;
		this.ghi = ghi;
		this.hienThi = hienThi;
		this.nhatKy = nhatKy;
	}

	@Transactional
	public BanGhiChiSoResponse xacMinh(PhamViTruyCap phamVi, String readingId, XacMinhNgoaiLeRequest request) {
		this.khoaTinhPhi.giuKhoaChung();
		NguoiGhiChiSo.PhienXacMinh phien = this.nguoiGhi.xacMinh(phamVi);
		NhapLieuNgoaiLe.XacMinh moi = NhapLieuNgoaiLe.xacMinh(request);
		String ma = NhapLieuChiSo.maBanGhi(readingId);
		if (ma == null) {
			throw DongHoLoi.khongThay();
		}
		// Đọc chưa khóa chỉ để biết đồng hồ và kỳ; hai giá trị này không bao giờ đổi
		BanGhiChiSoDong chuaKhoa = this.query.theoMa(ma).orElseThrow(DongHoLoi::khongThay);
		DongHoDong dongHo = this.khoaDongHo.khoa(phamVi, chuaKhoa.maDongHo(), this.nguoiGhi.kyHienTai()).dong();
		List<BanGhiChiSoDong> tuKy = this.query.khoaTuKy(dongHo.maDongHo(), chuaKhoa.kyGhiChiSo());
		if (tuKy.isEmpty() || !tuKy.get(0).maBanGhi().equals(ma)) {
			throw DongHoLoi.khongThay();
		}
		BanGhiChiSoDong banGhi = tuKy.get(0);
		if (!PhanLoaiChiSo.CHO_XAC_MINH.equals(banGhi.trangThaiGhi())) {
			throw BanGhiLoi.khongChoXacMinh();
		}
		BanGhiChiSoGhi.XacMinh xacMinh = new BanGhiChiSoGhi.XacMinh(phien.maNvbql(), moi.ghiChu(), phien.bayGio());
		DaDuyet daDuyet = new DaDuyet(null, List.of());
		if (moi.duyet()) {
			daDuyet = duyet(dongHo, banGhi, tuKy.subList(1, tuKy.size()), moi, xacMinh);
		}
		else {
			this.ghi.tuChoi(ma, xacMinh);
		}
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_XAC_MINH_NGOAI_LE, phien.maNguoiDung(),
				DoiTuongTacDong.banGhiChiSo(ma),
				ChiTietXacMinh.cua(banGhi, moi, daDuyet.luongTieuThu(), daDuyet.thayDoi())));
		return this.hienThi.dung(this.query.theoMa(ma).orElseThrow());
	}

	/**
	 * Duyệt không được làm đổi lượng đã dùng để lập thông báo phí (spec 0024, AC-19): bản
	 * ghi đang duyệt hay bản ghi có lượng đổi trong dây chuyền đã nằm trong
	 * {@code doan_tinh_phi}, hoặc đồng hồ đã ngừng, dây chuyền không có bản ghi đã ghi
	 * nhận (mốc mới thành mốc của đoạn ngừng) mà đoạn ngừng đã tính.
	 */
	private void kiemChuaTinhPhi(DongHoDong dongHo, BanGhiChiSoDong banGhi, List<DayChuyenKyTruoc.ThayDoi> thayDoi) {
		List<String> maLuongDoi = new ArrayList<>(List.of(banGhi.maBanGhi()));
		thayDoi.stream()
			.filter(t -> t.luongMoi() != null)
			.map(DayChuyenKyTruoc.ThayDoi::maBanGhi)
			.forEach(maLuongDoi::add);
		boolean doanNgungDoi = GiaTriDongHo.NGUNG_SU_DUNG.equals(dongHo.trangThai())
				&& thayDoi.stream().noneMatch(t -> t.luongMoi() != null)
				&& this.khoaTinhPhi.doanNgungDaTinhPhi(dongHo.maDongHo());
		if (doanNgungDoi || this.khoaTinhPhi.banGhiDaTinhPhi(maLuongDoi)) {
			throw BanGhiLoi.daTinhPhi();
		}
	}

	/** Kiểm mọi luật theo thứ tự của AC-7 trước khi ghi bất cứ gì. */
	private DaDuyet duyet(DongHoDong dongHo, BanGhiChiSoDong banGhi, List<BanGhiChiSoDong> kySau,
			NhapLieuNgoaiLe.XacMinh moi, BanGhiChiSoGhi.XacMinh xacMinh) {
		this.query.choCuNhat(banGhi.maDongHo(), banGhi.kyGhiChiSo()).ifPresent(ky -> {
			throw BanGhiLoi.conBanGhiCuHon(ky);
		});
		BigDecimal chiSo = banGhi.chiSoHienTai();
		if (chiSo == null) {
			throw BanGhiLoi.thieuChiSo();
		}
		LuongNgoaiLe.KetQua ketQua = LuongNgoaiLe.tinh(moi.loaiNgoaiLe(), banGhi.chiSoKyTruoc(), chiSo, moi.dauVao());
		if (!ketQua.loi().isEmpty()) {
			throw BanGhiLoi.dauVaoXacMinh(ketQua.loi());
		}
		if (GiaTriDongHo.NGUNG_SU_DUNG.equals(dongHo.trangThai()) && dongHo.chiSoCuoi() != null
				&& chiSo.compareTo(dongHo.chiSoCuoi()) > 0) {
			throw BanGhiLoi.vuotChiSoCuoi(chiSo, dongHo.chiSoCuoi());
		}
		List<DayChuyenKyTruoc.ThayDoi> thayDoi = DayChuyenKyTruoc.tinh(kySau, chiSo);
		kiemChuaTinhPhi(dongHo, banGhi, thayDoi);
		LuongNgoaiLe.DauVao dauVao = moi.dauVao();
		this.ghi.duyet(banGhi.maBanGhi(), new BanGhiChiSoGhi.Duyet(moi.loaiNgoaiLe(), ketQua.luong(),
				dauVao.giaTriQuayVong(), dauVao.chiSoCuoiCu(), dauVao.chiSoDauMoi()), xacMinh);
		thayDoi.forEach(t -> this.ghi.doiMoc(t.maBanGhi(), t.chiSoKyTruocMoi(), t.luongMoi()));
		return new DaDuyet(ketQua.luong(), thayDoi);
	}

}
