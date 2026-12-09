-- Giới hạn đăng nhập theo IP (spec 0030). Cùng hình dạng với dang_nhap_sai_dinh_danh để dùng
-- lại câu giữ lượt của spec 0009.
CREATE TABLE dang_nhap_sai_ip (
    khoa_ip VARCHAR(45) PRIMARY KEY,
    so_lan_sai INTEGER DEFAULT 0 NOT NULL,
    khoa_tam_den TIMESTAMPTZ NULL,
    lan_sai_cuoi_luc TIMESTAMPTZ NULL,
    CONSTRAINT chk_dang_nhap_sai_ip_khoa_ip CHECK (khoa_ip ~ '^([0-9]{1,3}(\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$'),
    CONSTRAINT chk_dang_nhap_sai_ip_so_lan_sai CHECK (so_lan_sai >= 0)
);

COMMENT ON TABLE dang_nhap_sai_ip IS
    'Bộ đếm đăng nhập sai theo IP (spec 0030); IPv6 gộp theo /64';

-- Cho job dọn (AC-12)
CREATE INDEX idx_dang_nhap_sai_ip_lan_sai_cuoi_luc ON dang_nhap_sai_ip (lan_sai_cuoi_luc);
