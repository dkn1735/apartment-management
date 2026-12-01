-- Kho tệp dùng chung và ảnh minh chứng chỉ số (spec 0021, AC-1).

-- anh_minh_chung đổi từ đường dẫn sang mã tệp; không chuyển được dữ liệu cũ nên dừng thay vì xóa
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM bang_ghi_chi_so WHERE anh_minh_chung IS NOT NULL) THEN
        RAISE EXCEPTION 'V24: bang_ghi_chi_so.anh_minh_chung đang có dữ liệu, cần xử lý tay trước khi chạy migration';
    END IF;
END $$;

CREATE SEQUENCE seq_tep_luu_tru AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

CREATE TABLE tep_luu_tru (
    ma_tep VARCHAR(30) PRIMARY KEY
        DEFAULT 'TLT' || lpad(nextval('seq_tep_luu_tru')::text, 8, '0'),
    muc_dich VARCHAR(40) NOT NULL,
    ten_goc VARCHAR(255) COLLATE "vi-VN-x-icu" NULL,
    loai_noi_dung VARCHAR(50) NOT NULL,
    dung_luong_byte BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    khoa_luu_tru VARCHAR(100) NOT NULL,
    ma_nguoi_tai VARCHAR(30) NOT NULL,
    tai_luc TIMESTAMPTZ NOT NULL,
    gan_luc TIMESTAMPTZ NULL,
    CONSTRAINT chk_tep_luu_tru_ma CHECK (ma_tep ~ '^TLT[0-9]{8}$'),
    CONSTRAINT chk_tlt_muc_dich CHECK (muc_dich IN ('Ảnh chỉ số')),
    CONSTRAINT chk_tlt_loai_noi_dung CHECK (loai_noi_dung IN ('image/jpeg', 'image/png', 'image/webp')),
    CONSTRAINT chk_tlt_dung_luong CHECK (dung_luong_byte > 0),
    CONSTRAINT chk_tlt_sha256 CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT uq_tlt_khoa_luu_tru UNIQUE (khoa_luu_tru),
    CONSTRAINT fk_tlt_nguoi_tai FOREIGN KEY (ma_nguoi_tai) REFERENCES nguoi_dung_he_thong (ma_nguoi_dung)
);

CREATE INDEX idx_tep_luu_tru_ma_nguoi_tai ON tep_luu_tru (ma_nguoi_tai);
CREATE INDEX idx_tlt_chua_gan ON tep_luu_tru (tai_luc) WHERE gan_luc IS NULL;

ALTER TABLE bang_ghi_chi_so ALTER COLUMN anh_minh_chung TYPE VARCHAR(30);

-- UNIQUE đồng thời làm index của khóa ngoại
ALTER TABLE bang_ghi_chi_so
    ADD CONSTRAINT fk_bgcs_anh_minh_chung FOREIGN KEY (anh_minh_chung) REFERENCES tep_luu_tru (ma_tep),
    ADD CONSTRAINT uq_bgcs_anh_minh_chung UNIQUE (anh_minh_chung);
