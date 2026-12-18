package vn.edu.hust.chungcu.auth.repository;

import static vn.edu.hust.chungcu.auth.repository.VaiTroQuery.DIEU_KIEN_NHAN_EMAIL;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Ba cột tùy chọn cảnh báo IP trên {@code quan_tri_vien} (spec 0036, 0040). */
@Repository
public class TuyChonCanhBaoIpRepository {

	private static final String DOC = """
			SELECT nhan_canh_bao_sap_chan, nhan_canh_bao_da_chan, nhan_tom_tat_canh_bao_ip FROM quan_tri_vien
			WHERE ma_nguoi_dung = :ma""";

	/** Người nhận thư tóm tắt: bật công tắc tóm tắt và ít nhất một công tắc mức. */
	private static final String DIEU_KIEN_TOM_TAT = "(q.nhan_tom_tat_canh_bao_ip "
			+ "AND (q.nhan_canh_bao_sap_chan OR q.nhan_canh_bao_da_chan))";

	private static final String TONG_HOP = """
			SELECT coalesce(bool_or(q.nhan_canh_bao_sap_chan) FILTER (WHERE q.ma_nguoi_dung = :ma), false) AS toi_sap,
			       coalesce(bool_or(q.nhan_canh_bao_da_chan) FILTER (WHERE q.ma_nguoi_dung = :ma), false) AS toi_da,
			       count(*) FILTER (WHERE q.ma_nguoi_dung <> :ma AND q.nhan_canh_bao_sap_chan) AS khac_sap,
			       count(*) FILTER (WHERE q.ma_nguoi_dung <> :ma AND q.nhan_canh_bao_da_chan) AS khac_da,
			       coalesce(bool_or(%1$s) FILTER (WHERE q.ma_nguoi_dung = :ma), false) AS toi_tom_tat,
			       count(*) FILTER (WHERE q.ma_nguoi_dung <> :ma AND %1$s) AS khac_tom_tat
			FROM quan_tri_vien q
			JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = q.ma_nguoi_dung
			WHERE\s""".formatted(DIEU_KIEN_TOM_TAT) + DIEU_KIEN_NHAN_EMAIL;

	private final JdbcClient jdbc;

	public TuyChonCanhBaoIpRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Người gọi có đang là người nhận từng mức không, và số người nhận khác của mức đó.
	 * Cùng điều kiện với {@link VaiTroQuery#emailQuanTriVienNhan}.
	 */
	public record TongHopNguoiNhan(boolean toiNhanSapChan, boolean toiNhanDaChan, boolean toiNhanTomTat,
			long soKhacNhanSapChan, long soKhacNhanDaChan, long soKhacNhanTomTat) {
	}

	/** Rỗng khi người dùng không còn là Quản trị viên. */
	public Optional<TuyChonCanhBaoIp> doc(String maNguoiDung) {
		return doc(DOC, maNguoiDung);
	}

	/** Như {@link #doc} và khóa dòng tới hết transaction, để giá trị trước là đúng. */
	public Optional<TuyChonCanhBaoIp> khoaVaDoc(String maNguoiDung) {
		return doc(DOC + " FOR UPDATE", maNguoiDung);
	}

	public void capNhat(String maNguoiDung, TuyChonCanhBaoIp tuyChon) {
		this.jdbc.sql("""
				UPDATE quan_tri_vien
				SET nhan_canh_bao_sap_chan = :sapChan, nhan_canh_bao_da_chan = :daChan,
				    nhan_tom_tat_canh_bao_ip = :tomTat
				WHERE ma_nguoi_dung = :ma""")
			.param("sapChan", tuyChon.nhanSapChan())
			.param("daChan", tuyChon.nhanDaChan())
			.param("tomTat", tuyChon.nhanTomTat())
			.param("ma", maNguoiDung)
			.update();
	}

	public TongHopNguoiNhan tongHop(String maNguoiDung) {
		return this.jdbc.sql(TONG_HOP)
			.param("ma", maNguoiDung)
			.query((rs, rowNum) -> new TongHopNguoiNhan(rs.getBoolean("toi_sap"), rs.getBoolean("toi_da"),
					rs.getBoolean("toi_tom_tat"), rs.getLong("khac_sap"), rs.getLong("khac_da"),
					rs.getLong("khac_tom_tat")))
			.single();
	}

	private Optional<TuyChonCanhBaoIp> doc(String sql, String maNguoiDung) {
		return this.jdbc.sql(sql)
			.param("ma", maNguoiDung)
			.query((rs, rowNum) -> new TuyChonCanhBaoIp(rs.getBoolean("nhan_canh_bao_sap_chan"),
					rs.getBoolean("nhan_canh_bao_da_chan"), rs.getBoolean("nhan_tom_tat_canh_bao_ip")))
			.optional();
	}

}
