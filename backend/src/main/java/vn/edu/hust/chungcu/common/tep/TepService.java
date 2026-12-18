package vn.edu.hust.chungcu.common.tep;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Kho tệp dùng chung của các phân hệ (spec 0021). Không biết gì về quyền: phân hệ gọi tự
 * kiểm quyền và phạm vi trước khi tải lên, gắn hay mở một tệp.
 */
@Service
public class TepService {

	private static final Logger log = LoggerFactory.getLogger(TepService.class);

	private static final DateTimeFormatter NAM_THANG = DateTimeFormatter.ofPattern("yyyy/MM");

	private final LuuTruTep luuTru;

	private final TepRepository repository;

	private final Clock clock;

	private final ZoneId muiGio;

	private final TransactionTemplate giaoDich;

	TepService(LuuTruTep luuTru, TepRepository repository, Clock clock, AppProperties properties,
			PlatformTransactionManager transactionManager) {
		this.luuTru = luuTru;
		this.repository = repository;
		this.clock = clock;
		this.muiGio = properties.timezone();
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	/**
	 * Lưu một tệp chưa gắn (AC-2). Gọi ngoài transaction: nội dung được ghi xong rồi mới
	 * chèn dòng.
	 * @param tenGoc tên client gửi, được làm sạch, chỉ để hiển thị
	 */
	public TepDaTaiLen taiLen(MucDichTep mucDich, String tenGoc, InputStream noiDung, String maNguoiTai) {
		byte[] dau = docDau(noiDung);
		if (dau.length == 0) {
			throw TepLoi.rong();
		}
		LoaiTep loai = LoaiTep.tuByteDau(dau).filter(mucDich::nhan).orElseThrow(() -> TepLoi.loaiKhongHoTro(mucDich));
		Instant bayGio = Instant.now(this.clock);
		String khoa = NAM_THANG.format(bayGio.atZone(this.muiGio)) + "/" + UUID.randomUUID();
		DemVaBam dem = new DemVaBam(new SequenceInputStream(new ByteArrayInputStream(dau), noiDung),
				mucDich.gioiHanByte());
		ghi(khoa, dem);
		TepRepository.TepMoi moi = new TepRepository.TepMoi(mucDich.giaTri(), TenGoc.lamSach(tenGoc),
				loai.loaiNoiDung(), dem.soByte(), dem.maBam(), khoa, maNguoiTai, bayGio);
		String maTep = chen(moi);
		log.info("Đã tải tệp maTep={} dungLuongByte={} maNguoiTai={}", maTep, moi.dungLuongByte(), maNguoiTai);
		return new TepDaTaiLen(maTep, moi.loaiNoiDung(), moi.dungLuongByte(), bayGio);
	}

	/**
	 * Gắn tệp trong transaction của thao tác trỏ tới nó (AC-4); chỉ người đã tải gắn
	 * được, một lần. Gọi trước câu SQL ghi khóa ngoại, để job dọn không xóa được dòng.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void gan(String maTep, MucDichTep mucDich, String maNguoiGoi) {
		if (!ganNeuDuoc(maTep, mucDich, maNguoiGoi)) {
			throw TepLoi.khongGanDuoc();
		}
	}

	/**
	 * Như {@link #gan} nhưng trả {@code false} thay vì ném lỗi, để người gọi gom mọi mã
	 * hỏng trước khi báo (spec 0039, AC-4).
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean ganNeuDuoc(String maTep, MucDichTep mucDich, String maNguoiGoi) {
		return this.repository.gan(maTep, mucDich.giaTri(), maNguoiGoi, Instant.now(this.clock)) == 1;
	}

	/**
	 * Ném 429 khi người tải đã đủ số tệp chưa gắn của mục đích. Phân hệ gọi một lần,
	 * trước khi đọc body; {@link #taiLen} không đếm lại (spec 0039, AC-4).
	 */
	public void kiemConChoTai(MucDichTep mucDich, String maNguoiTai) {
		int toiDa = mucDich.toiDaChuaGan();
		if (toiDa > 0 && this.repository.demChuaGan(maNguoiTai, mucDich.giaTri()) >= toiDa) {
			throw TepLoi.quaNhieuChuaGan();
		}
	}

	/** Thông tin các tệp theo mã, đọc trong transaction của người gọi. */
	public Map<String, ThongTinTep> thongTin(Collection<String> maTep) {
		if (maTep.isEmpty()) {
			return Map.of();
		}
		return this.repository.thongTin(maTep).stream().collect(Collectors.toMap(ThongTinTep::maTep, t -> t));
	}

	/**
	 * Xóa tệp chưa gắn của chính người tải; mọi ca khác không làm gì (spec 0039, AC-4).
	 * Xóa dòng trong transaction ngắn riêng, commit rồi mới xóa nội dung trên đĩa.
	 */
	public void xoaChuaGanCuaToi(String maTep, MucDichTep mucDich, String maNguoiTai) {
		String khoa = this.giaoDich
			.execute(status -> this.repository.xoaChuaGanCua(maTep, mucDich.giaTri(), maNguoiTai).orElse(null));
		if (khoa != null) {
			xoaBo(khoa);
		}
	}

	/**
	 * Mở nội dung của một tệp đang được trỏ tới. Gọi ngoài transaction của người gọi để
	 * luồng không giữ kết nối database.
	 */
	public NoiDungTep moNoiDung(String maTep) {
		TepRepository.TepDong tep = this.repository.theoMa(maTep)
			.orElseThrow(() -> new IllegalStateException("Không có dòng tệp " + maTep));
		try {
			return new NoiDungTep(tep.loaiNoiDung(), LoaiTep.tuLoaiNoiDung(tep.loaiNoiDung()).duoi(),
					tep.dungLuongByte(), new InputStreamResource(this.luuTru.doc(tep.khoaLuuTru())));
		}
		catch (IOException ex) {
			log.error("Mất nội dung tệp maTep={}", maTep, ex);
			throw TepLoi.matNoiDung();
		}
	}

	private static byte[] docDau(InputStream noiDung) {
		try {
			return noiDung.readNBytes(LoaiTep.SO_BYTE_NHAN_DANG);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private void ghi(String khoa, InputStream noiDung) {
		try {
			this.luuTru.ghi(khoa, noiDung);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Không ghi được tệp", ex);
		}
	}

	/** Chèn lỗi thì xóa nội dung vừa ghi rồi mới ném lỗi (AC-2). */
	private String chen(TepRepository.TepMoi moi) {
		boolean xong = false;
		try {
			String ma = this.giaoDich.execute(status -> this.repository.them(moi));
			xong = true;
			return ma;
		}
		finally {
			if (!xong) {
				xoaBo(moi.khoaLuuTru());
			}
		}
	}

	private void xoaBo(String khoa) {
		try {
			this.luuTru.xoa(khoa);
		}
		catch (IOException ex) {
			log.warn("Không xóa được tệp lạc khoa={}", khoa, ex);
		}
	}

}
