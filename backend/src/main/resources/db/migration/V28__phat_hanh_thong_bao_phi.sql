-- Spec 0026: phát hành thông báo phí hàng loạt. Thêm người và lúc phát hành, CHECK đồng bộ với trạng thái,
-- và bảng hàng đợi thu_bao_phi (một dòng một email của một cư dân về một thông báo trong một lần gửi).
-- Phần nạp dùng cứng Asia/Ho_Chi_Minh (SQL không đọc được app.timezone), khớp giá trị mặc định của app.timezone.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM thong_bao_phi WHERE trang_thai_phat_hanh <> 'Bản nháp' AND ngay_phat_hanh IS NULL) THEN
        RAISE EXCEPTION 'V28 cần mọi thông báo đã phát hành rộng có ngay_phat_hanh';
    END IF;
    IF EXISTS (SELECT 1 FROM thong_bao_phi WHERE trang_thai_phat_hanh = 'Bản nháp' AND ngay_phat_hanh IS NOT NULL) THEN
        RAISE EXCEPTION 'V28 cần mọi bản nháp có ngay_phat_hanh rỗng';
    END IF;
END
$$;

ALTER TABLE thong_bao_phi
    ADD COLUMN phat_hanh_luc TIMESTAMPTZ NULL,
    ADD COLUMN ma_ke_toan_phat_hanh VARCHAR(30) NULL,
    ADD CONSTRAINT fk_tbp_ketoan_phathanh FOREIGN KEY (ma_ke_toan_phat_hanh) REFERENCES ke_toan (ma_nv);
CREATE INDEX idx_tbp_ketoan_phathanh ON thong_bao_phi (ma_ke_toan_phat_hanh);

UPDATE thong_bao_phi
SET phat_hanh_luc = (ngay_phat_hanh + time '08:00') AT TIME ZONE 'Asia/Ho_Chi_Minh',
    ma_ke_toan_phat_hanh = ma_ke_toan
WHERE trang_thai_phat_hanh <> 'Bản nháp';

ALTER TABLE thong_bao_phi
    ADD CONSTRAINT chk_tbp_phathanh_dongbo CHECK (
        (trang_thai_phat_hanh = 'Bản nháp'
            AND ngay_phat_hanh IS NULL AND phat_hanh_luc IS NULL AND ma_ke_toan_phat_hanh IS NULL)
        OR (trang_thai_phat_hanh <> 'Bản nháp'
            AND ngay_phat_hanh IS NOT NULL AND phat_hanh_luc IS NOT NULL AND ma_ke_toan_phat_hanh IS NOT NULL));

CREATE SEQUENCE seq_thu_bao_phi AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

CREATE TABLE thu_bao_phi (
    ma_thu VARCHAR(30) PRIMARY KEY
        DEFAULT 'THU' || lpad(nextval('seq_thu_bao_phi')::text, 8, '0'),
    ma_thong_bao_phi VARCHAR(30) NOT NULL,
    ma_cu_dan VARCHAR(30) NOT NULL,
    lan_gui SMALLINT NOT NULL,
    trang_thai VARCHAR(20) NOT NULL,
    tao_luc TIMESTAMPTZ NOT NULL,
    xu_ly_luc TIMESTAMPTZ NULL,
    loi VARCHAR(200) NULL,
    CONSTRAINT chk_thu_bao_phi_ma CHECK (ma_thu ~ '^THU[0-9]{8}$'),
    CONSTRAINT fk_thu_bao_phi_tbp FOREIGN KEY (ma_thong_bao_phi) REFERENCES thong_bao_phi (ma_thong_bao_phi),
    CONSTRAINT fk_thu_bao_phi_cudan FOREIGN KEY (ma_cu_dan) REFERENCES cu_dan (ma_cu_dan),
    CONSTRAINT chk_thu_bao_phi_lan CHECK (lan_gui >= 1),
    CONSTRAINT uq_thu_bao_phi_lan UNIQUE (ma_thong_bao_phi, ma_cu_dan, lan_gui),
    CONSTRAINT chk_thu_bao_phi_trang_thai CHECK (trang_thai IN ('Chờ gửi', 'Đã gửi', 'Thất bại', 'Bỏ qua')),
    CONSTRAINT chk_thu_bao_phi_xu_ly CHECK ((trang_thai = 'Chờ gửi') = (xu_ly_luc IS NULL)),
    CONSTRAINT chk_thu_bao_phi_loi CHECK (loi IS NULL OR trang_thai = 'Thất bại')
);
CREATE INDEX idx_thu_bao_phi_tbp ON thu_bao_phi (ma_thong_bao_phi);
CREATE INDEX idx_thu_bao_phi_cudan ON thu_bao_phi (ma_cu_dan);
CREATE INDEX idx_thu_bao_phi_cho ON thu_bao_phi (tao_luc, ma_thu) WHERE trang_thai = 'Chờ gửi';
