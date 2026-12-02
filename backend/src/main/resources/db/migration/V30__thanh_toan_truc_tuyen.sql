-- Spec 0028: thanh toán trực tuyến qua cổng. Yêu cầu cổng ở bảng riêng; chỉ IPN hợp lệ mới
-- chèn giao dịch cổng vào giao_dich_thanh_toan. Biên nhận có mã kiểm tra HMAC.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM bien_nhan_dien_tu) THEN
        RAISE EXCEPTION 'V30 cần bảng bien_nhan_dien_tu rỗng để thêm cột ma_kiem_tra';
    END IF;
END
$$;

CREATE SEQUENCE seq_yeu_cau_thanh_toan_cong AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

CREATE TABLE yeu_cau_thanh_toan_cong (
    ma_yeu_cau VARCHAR(30) PRIMARY KEY
        DEFAULT 'TT' || lpad(nextval('seq_yeu_cau_thanh_toan_cong')::text, 8, '0'),
    ma_thong_bao_phi VARCHAR(30) NOT NULL,
    ma_cu_dan VARCHAR(30) NOT NULL,
    so_tien NUMERIC(15,2) NOT NULL,
    tao_luc TIMESTAMPTZ NOT NULL,
    het_han_luc TIMESTAMPTZ NOT NULL,
    trang_thai VARCHAR(30) NOT NULL,
    url_thanh_toan TEXT NOT NULL,
    ma_giao_dich VARCHAR(30) NULL,
    ma_phan_hoi_cong VARCHAR(10) NULL,
    ma_giao_dich_cong VARCHAR(30) NULL,
    ngan_hang VARCHAR(30) NULL,
    phan_hoi_luc TIMESTAMPTZ NULL,
    tham_so_phan_hoi JSONB NULL,
    CONSTRAINT chk_yctt_ma CHECK (ma_yeu_cau ~ '^TT[0-9]{8}$'),
    CONSTRAINT fk_yctt_thong_bao FOREIGN KEY (ma_thong_bao_phi) REFERENCES thong_bao_phi (ma_thong_bao_phi),
    CONSTRAINT fk_yctt_cu_dan FOREIGN KEY (ma_cu_dan) REFERENCES cu_dan (ma_cu_dan),
    CONSTRAINT fk_yctt_giao_dich FOREIGN KEY (ma_giao_dich) REFERENCES giao_dich_thanh_toan (ma_giao_dich),
    CONSTRAINT uq_yctt_giao_dich UNIQUE (ma_giao_dich),
    CONSTRAINT chk_yctt_so_tien CHECK (so_tien > 0 AND so_tien = trunc(so_tien)),
    CONSTRAINT chk_yctt_han CHECK (het_han_luc > tao_luc),
    CONSTRAINT chk_yctt_trang_thai CHECK (trang_thai IN ('Chờ thanh toán', 'Đã thanh toán', 'Thất bại', 'Hết hạn')),
    CONSTRAINT chk_yctt_da_thanh_toan CHECK ((trang_thai = 'Đã thanh toán') = (ma_giao_dich IS NOT NULL))
);

CREATE INDEX idx_yctt_thong_bao ON yeu_cau_thanh_toan_cong (ma_thong_bao_phi);
CREATE INDEX idx_yctt_cu_dan ON yeu_cau_thanh_toan_cong (ma_cu_dan);
CREATE UNIQUE INDEX uq_yctt_dang_mo ON yeu_cau_thanh_toan_cong (ma_thong_bao_phi)
    WHERE trang_thai = 'Chờ thanh toán';

ALTER TABLE giao_dich_thanh_toan
    DROP CONSTRAINT chk_gdt_huy,
    DROP CONSTRAINT chk_gdt_xac_nhan_tien_mat;

ALTER TABLE giao_dich_thanh_toan
    ADD CONSTRAINT chk_gdt_cong CHECK (phuong_thuc_thanh_toan <> 'Trực tuyến (Cổng thanh toán)'
        OR (ma_tham_chieu_hoa_don ~ '^TT[0-9]{8}$' AND ma_thong_bao_phi IS NOT NULL)),
    ADD CONSTRAINT chk_gdt_huy CHECK (phuong_thuc_thanh_toan = 'Chuyển khoản'
        OR (trang_thai_giao_dich = 'Đã hủy')
            = (ly_do_huy IS NOT NULL AND ma_ke_toan_huy IS NOT NULL AND huy_luc IS NOT NULL)),
    ADD CONSTRAINT chk_gdt_xac_nhan CHECK (phuong_thuc_thanh_toan = 'Chuyển khoản'
        OR trang_thai_giao_dich <> 'Thành công'
        OR (ma_ke_toan_doi_soat IS NOT NULL AND thoi_gian_doi_soat IS NOT NULL));

CREATE UNIQUE INDEX uq_gdt_tham_chieu_cong ON giao_dich_thanh_toan (ma_tham_chieu_hoa_don)
    WHERE phuong_thuc_thanh_toan = 'Trực tuyến (Cổng thanh toán)';

ALTER TABLE bien_nhan_dien_tu
    ADD COLUMN ma_kiem_tra VARCHAR(64) NOT NULL,
    ADD CONSTRAINT chk_bien_nhan_ma_kiem_tra CHECK (ma_kiem_tra ~ '^[0-9a-f]{64}$'),
    ADD CONSTRAINT chk_bien_nhan_sotien_nguyen CHECK (so_tien_xac_nhan = trunc(so_tien_xac_nhan));
