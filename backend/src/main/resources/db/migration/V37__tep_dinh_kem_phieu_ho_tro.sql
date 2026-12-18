-- Spec 0039: tệp ảnh, video đính kèm phiếu hỗ trợ.
-- tep_luu_tru nhận thêm mục đích 'Minh chứng sự cố' và hai loại video;
-- tep_dinh_kem thành bảng nối giữa phiếu và kho tệp.

ALTER TABLE tep_luu_tru DROP CONSTRAINT chk_tlt_muc_dich;
ALTER TABLE tep_luu_tru ADD CONSTRAINT chk_tlt_muc_dich
    CHECK (muc_dich IN ('Ảnh chỉ số', 'Minh chứng sự cố'));

ALTER TABLE tep_luu_tru DROP CONSTRAINT chk_tlt_loai_noi_dung;
ALTER TABLE tep_luu_tru ADD CONSTRAINT chk_tlt_loai_noi_dung
    CHECK (loai_noi_dung IN ('image/jpeg', 'image/png', 'image/webp', 'video/mp4', 'video/quicktime'));

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM tep_dinh_kem) THEN
        RAISE EXCEPTION 'tep_dinh_kem đang có dữ liệu: cần di chuyển sang tep_luu_tru trước khi chạy V37';
    END IF;
END
$$;

ALTER TABLE tep_dinh_kem
    DROP COLUMN ten_tep,
    DROP COLUMN dinh_dang,
    DROP COLUMN dung_luong_mb,
    DROP COLUMN duong_dan_luu_tru;

ALTER TABLE tep_dinh_kem ADD COLUMN ma_tep_luu_tru VARCHAR(30) NOT NULL;

ALTER TABLE tep_dinh_kem
    ADD CONSTRAINT fk_tdk_tep_luu_tru FOREIGN KEY (ma_tep_luu_tru) REFERENCES tep_luu_tru (ma_tep),
    -- UNIQUE đồng thời làm index của khóa ngoại
    ADD CONSTRAINT uq_tdk_tep_luu_tru UNIQUE (ma_tep_luu_tru);
