-- Phân công nhân viên theo tòa nhà (spec 0022, AC-13).

CREATE TABLE phan_cong_toa_nha (
    ma_nguoi_dung VARCHAR(30) NOT NULL,
    ma_toa_nha VARCHAR(20) NOT NULL,
    gan_luc TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_phan_cong_toa_nha PRIMARY KEY (ma_nguoi_dung, ma_toa_nha),
    CONSTRAINT fk_phan_cong_toa_nha_nguoi_dung FOREIGN KEY (ma_nguoi_dung)
        REFERENCES nguoi_dung_he_thong (ma_nguoi_dung) ON DELETE RESTRICT,
    CONSTRAINT fk_phan_cong_toa_nha_toa_nha FOREIGN KEY (ma_toa_nha)
        REFERENCES toa_nha (ma_toa_nha) ON DELETE RESTRICT
);

CREATE INDEX idx_phan_cong_toa_nha_ma_toa_nha ON phan_cong_toa_nha (ma_toa_nha);

-- Không nhân viên nào mất tòa họ đang thấy: gán mọi người có vai trò theo tòa vào mọi tòa hiện có
INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha, gan_luc)
SELECT nv.ma_nguoi_dung, t.ma_toa_nha, now()
FROM (
    SELECT ma_nguoi_dung FROM nhan_vien_bql
    UNION
    SELECT ma_nguoi_dung FROM nhan_vien_ky_thuat
    UNION
    SELECT ma_nguoi_dung FROM nhan_vien_bao_ve) AS nv
CROSS JOIN toa_nha t;
