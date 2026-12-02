-- Spec 0024: tính thông báo phí kỳ. Thông báo và dòng chi tiết chưa có code ghi nên phải trống;
-- không chuyển dữ liệu cũ (dọn tay rồi chạy lại nếu DB dev từng bị chèn tay).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM chi_tiet_khoan_phi) OR EXISTS (SELECT 1 FROM thong_bao_phi) THEN
        RAISE EXCEPTION 'V27 cần bảng chi_tiet_khoan_phi và thong_bao_phi rỗng';
    END IF;
END
$$;

-- thong_bao_phi: lúc tính gần nhất, tiền là số nguyên đồng, index theo kỳ cho danh sách.
ALTER TABLE thong_bao_phi ADD COLUMN tinh_luc TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE thong_bao_phi ALTER COLUMN tinh_luc DROP DEFAULT;
ALTER TABLE thong_bao_phi
    ADD CONSTRAINT chk_tbp_tongtien_nguyen CHECK (tong_tien_phai_thu = trunc(tong_tien_phai_thu)),
    ADD CONSTRAINT chk_tbp_duno_nguyen CHECK (du_no_con_lai = trunc(du_no_con_lai));
CREATE INDEX idx_thong_bao_phi_ky ON thong_bao_phi (ky_tinh_phi, ma_can_ho);

-- chi_tiet_khoan_phi: liên kết với chỉ số chuyển sang doan_tinh_phi nên bỏ cột (kéo theo UNIQUE và khóa ngoại).
ALTER TABLE chi_tiet_khoan_phi DROP COLUMN ma_ban_ghi_chi_so;
ALTER TABLE chi_tiet_khoan_phi
    ADD COLUMN khoan_phi VARCHAR(30) NOT NULL,
    ADD COLUMN bac SMALLINT NULL,
    ADD COLUMN thu_tu SMALLINT NOT NULL,
    ADD COLUMN ghi_chu VARCHAR(500) COLLATE "vi-VN-x-icu" NULL;
ALTER TABLE chi_tiet_khoan_phi
    ADD CONSTRAINT chk_ctkp_thanhtien_nguyen CHECK (thanh_tien = trunc(thanh_tien)),
    ADD CONSTRAINT chk_ctkp_khoan_phi CHECK (khoan_phi IN ('PHI_QUAN_LY', 'GUI_XE_O_TO', 'GUI_XE_MAY',
        'GUI_XE_MAY_DIEN', 'GUI_XE_DAP', 'DIEN', 'NUOC')),
    ADD CONSTRAINT chk_ctkp_bac CHECK (
        (khoan_phi IN ('DIEN', 'NUOC')) = (bac IS NOT NULL) AND (bac IS NULL OR bac BETWEEN 1 AND 10)),
    ADD CONSTRAINT chk_ctkp_thu_tu CHECK (thu_tu >= 1),
    ADD CONSTRAINT uq_ctkp_thongbao_thutu UNIQUE (ma_thong_bao_phi, thu_tu);

-- Đoạn tiêu thụ đã dùng để lập phí: một đoạn chỉ được tính một lần.
CREATE TABLE doan_tinh_phi (
    ma_dong_ho VARCHAR(30) NOT NULL,
    ky_tinh_phi VARCHAR(7) NOT NULL,
    nguon VARCHAR(20) NOT NULL,
    ma_thong_bao_phi VARCHAR(30) NOT NULL,
    ma_ban_ghi_chi_so VARCHAR(30) NULL,
    luong_tieu_thu NUMERIC(12,2) NOT NULL,
    CONSTRAINT pk_doan_tinh_phi PRIMARY KEY (ma_dong_ho, ky_tinh_phi, nguon),
    CONSTRAINT fk_doan_tinh_phi_dong_ho FOREIGN KEY (ma_dong_ho) REFERENCES dong_ho_tieu_thu (ma_dong_ho),
    CONSTRAINT fk_doan_tinh_phi_tbp FOREIGN KEY (ma_thong_bao_phi)
        REFERENCES thong_bao_phi (ma_thong_bao_phi) ON DELETE CASCADE,
    CONSTRAINT fk_doan_tinh_phi_ban_ghi FOREIGN KEY (ma_ban_ghi_chi_so) REFERENCES bang_ghi_chi_so (ma_ban_ghi),
    CONSTRAINT chk_doan_tinh_phi_ky CHECK (ky_tinh_phi ~ '^[0-9]{4}-(0[1-9]|1[0-2])$'),
    CONSTRAINT chk_doan_tinh_phi_nguon CHECK (nguon IN ('BAN_GHI', 'DOAN_NGUNG')),
    CONSTRAINT chk_doan_tinh_phi_ban_ghi CHECK ((nguon = 'BAN_GHI') = (ma_ban_ghi_chi_so IS NOT NULL)),
    CONSTRAINT chk_doan_tinh_phi_luong CHECK (luong_tieu_thu >= 0)
);
CREATE INDEX idx_doan_tinh_phi_tbp ON doan_tinh_phi (ma_thong_bao_phi);
CREATE INDEX idx_doan_tinh_phi_ban_ghi ON doan_tinh_phi (ma_ban_ghi_chi_so);

-- Lịch sử trạng thái thẻ xe để tính phí đúng cho kỳ đã qua. Phần nạp dùng cứng Asia/Ho_Chi_Minh
-- (SQL không đọc được app.timezone), khớp giá trị mặc định của app.timezone.
CREATE SEQUENCE seq_lich_su_trang_thai_phuong_tien AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

CREATE TABLE lich_su_trang_thai_phuong_tien (
    ma_lich_su VARCHAR(30) PRIMARY KEY
        DEFAULT 'LSX' || lpad(nextval('seq_lich_su_trang_thai_phuong_tien')::text, 8, '0'),
    ma_phuong_tien VARCHAR(30) NOT NULL,
    trang_thai VARCHAR(40) NOT NULL,
    tu_ngay DATE NOT NULL,
    ghi_luc TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_lich_su_phuong_tien_ma CHECK (ma_lich_su ~ '^LSX[0-9]{8}$'),
    CONSTRAINT fk_lich_su_phuong_tien FOREIGN KEY (ma_phuong_tien) REFERENCES phuong_tien (ma_phuong_tien),
    CONSTRAINT chk_lich_su_phuong_tien_trang_thai CHECK (
        trang_thai IN ('Chờ duyệt', 'Đang hoạt động', 'Tạm dừng', 'Từ chối', 'Đã hủy'))
);
CREATE INDEX idx_lich_su_phuong_tien_xe_ngay ON lich_su_trang_thai_phuong_tien (ma_phuong_tien, tu_ngay);

INSERT INTO lich_su_trang_thai_phuong_tien (ma_phuong_tien, trang_thai, tu_ngay, ghi_luc)
SELECT ma_phuong_tien, trang_thai_dang_ky, (tao_luc AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, tao_luc
FROM phuong_tien;
