-- Spec 0027: thu tiền mặt, đối soát và gạch nợ. Làm dày giao_dich_thanh_toan, không thêm bảng.
-- Phiếu thu là nhóm giao dịch tiền mặt cùng ma_tham_chieu_hoa_don dạng PT + 8 số.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM giao_dich_thanh_toan
               WHERE phuong_thuc_thanh_toan = 'Tiền mặt' AND ma_thong_bao_phi IS NULL) THEN
        RAISE EXCEPTION 'V29 cần mọi giao dịch tiền mặt có ma_thong_bao_phi';
    END IF;
END
$$;

ALTER TABLE giao_dich_thanh_toan
    ADD COLUMN ma_ke_toan_thu VARCHAR(30) NULL,
    ADD COLUMN ma_yeu_cau_thu UUID NULL,
    ADD COLUMN phan_loai_luc TIMESTAMPTZ NULL,
    ADD COLUMN ghi_chu_doi_soat VARCHAR(500) COLLATE "vi-VN-x-icu" NULL,
    ADD COLUMN ly_do_huy VARCHAR(500) COLLATE "vi-VN-x-icu" NULL,
    ADD COLUMN ma_ke_toan_huy VARCHAR(30) NULL,
    ADD COLUMN huy_luc TIMESTAMPTZ NULL,
    ADD CONSTRAINT fk_gdt_ketoan_thu FOREIGN KEY (ma_ke_toan_thu) REFERENCES ke_toan (ma_nv),
    ADD CONSTRAINT fk_gdt_ketoan_huy FOREIGN KEY (ma_ke_toan_huy) REFERENCES ke_toan (ma_nv);
CREATE INDEX idx_gdt_ketoan_thu ON giao_dich_thanh_toan (ma_ke_toan_thu);
CREATE INDEX idx_gdt_ketoan_huy ON giao_dich_thanh_toan (ma_ke_toan_huy);

-- Nạp dữ liệu cũ: tham chiếu tiền mặt sai định dạng đổi thành PT9 + 7 số theo thứ tự tham chiếu cũ.
UPDATE giao_dich_thanh_toan g
SET ma_tham_chieu_hoa_don = 'PT9' || lpad(s.stt::text, 7, '0')
FROM (SELECT ma_giao_dich, row_number() OVER (ORDER BY ma_tham_chieu_hoa_don, ma_giao_dich) AS stt
      FROM giao_dich_thanh_toan
      WHERE phuong_thuc_thanh_toan = 'Tiền mặt' AND ma_tham_chieu_hoa_don !~ '^PT[0-9]{8}$') s
WHERE g.ma_giao_dich = s.ma_giao_dich;

UPDATE giao_dich_thanh_toan g
SET ma_ke_toan_thu = COALESCE(g.ma_ke_toan_doi_soat, t.ma_ke_toan), ma_yeu_cau_thu = gen_random_uuid()
FROM thong_bao_phi t
WHERE g.ma_thong_bao_phi = t.ma_thong_bao_phi AND g.phuong_thuc_thanh_toan = 'Tiền mặt';

ALTER TABLE giao_dich_thanh_toan
    ADD CONSTRAINT chk_gdt_sotien_nguyen CHECK (so_tien_giao_dich = trunc(so_tien_giao_dich)),
    ADD CONSTRAINT chk_gdt_tien_mat CHECK (phuong_thuc_thanh_toan <> 'Tiền mặt'
        OR (ma_tham_chieu_hoa_don ~ '^PT[0-9]{8}$' AND ma_ke_toan_thu IS NOT NULL AND ma_yeu_cau_thu IS NOT NULL)),
    ADD CONSTRAINT chk_gdt_tien_mat_thong_bao CHECK (phuong_thuc_thanh_toan <> 'Tiền mặt'
        OR ma_thong_bao_phi IS NOT NULL),
    ADD CONSTRAINT chk_gdt_huy CHECK (phuong_thuc_thanh_toan <> 'Tiền mặt'
        OR (trang_thai_giao_dich = 'Đã hủy')
            = (ly_do_huy IS NOT NULL AND ma_ke_toan_huy IS NOT NULL AND huy_luc IS NOT NULL)),
    ADD CONSTRAINT chk_gdt_xac_nhan_tien_mat CHECK (phuong_thuc_thanh_toan <> 'Tiền mặt'
        OR trang_thai_giao_dich <> 'Thành công'
        OR (ma_ke_toan_doi_soat IS NOT NULL AND thoi_gian_doi_soat IS NOT NULL)),
    ADD CONSTRAINT chk_gdt_thanh_cong_ket_qua CHECK (trang_thai_giao_dich <> 'Thành công'
        OR ket_qua_doi_soat IN ('Khớp', 'Chênh lệch')),
    ADD CONSTRAINT uq_gdt_yeu_cau_thong_bao UNIQUE (ma_yeu_cau_thu, ma_thong_bao_phi);

CREATE UNIQUE INDEX uq_gdt_phieu_thong_bao ON giao_dich_thanh_toan (ma_tham_chieu_hoa_don, ma_thong_bao_phi)
    WHERE phuong_thuc_thanh_toan = 'Tiền mặt';
CREATE INDEX idx_gdt_tham_chieu ON giao_dich_thanh_toan (ma_tham_chieu_hoa_don);
CREATE INDEX idx_gdt_trang_thai ON giao_dich_thanh_toan (trang_thai_giao_dich, ket_qua_doi_soat);

CREATE SEQUENCE seq_phieu_thu AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;
