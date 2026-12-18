-- Gửi và theo dõi phiếu yêu cầu hỗ trợ (spec 0038).

-- Vị trí sự cố do cư dân nhập, tùy chọn
ALTER TABLE phieu_yeu_cau_ho_tro ADD COLUMN vi_tri VARCHAR(200) COLLATE "vi-VN-x-icu" NULL;

CREATE SEQUENCE seq_lich_su_phieu_ho_tro AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE;

-- Dòng thời gian của phiếu: mỗi lần đổi trạng thái thêm một dòng, không sửa không xóa
CREATE TABLE lich_su_phieu_ho_tro (
    ma_lich_su VARCHAR(30) PRIMARY KEY
        DEFAULT 'LSP' || lpad(nextval('seq_lich_su_phieu_ho_tro')::text, 8, '0'),
    ma_ticket VARCHAR(30) NOT NULL,
    trang_thai VARCHAR(40) NOT NULL,
    thoi_diem TIMESTAMPTZ NOT NULL,
    ma_nguoi_thuc_hien VARCHAR(30) NOT NULL,
    ghi_chu TEXT NULL,
    CONSTRAINT chk_lich_su_phieu_ho_tro_ma CHECK (ma_lich_su ~ '^LSP[0-9]{8}$'),
    CONSTRAINT chk_lichsu_trangthai CHECK (trang_thai IN ('Chờ tiếp nhận', 'Từ chối tiếp nhận', 'Đã giao việc', 'Đang xử lý', 'Tạm hoãn / Chờ vật tư', 'Đã hoàn thành')),
    CONSTRAINT fk_lichsu_ticket FOREIGN KEY (ma_ticket)
        REFERENCES phieu_yeu_cau_ho_tro (ma_ticket),
    CONSTRAINT fk_lichsu_nguoidung FOREIGN KEY (ma_nguoi_thuc_hien)
        REFERENCES nguoi_dung_he_thong (ma_nguoi_dung)
);

COMMENT ON TABLE lich_su_phieu_ho_tro IS
    'Dòng thời gian xử lý phiếu yêu cầu hỗ trợ (spec 0038); dòng mới nhất khớp trang_thai_ticket của phiếu';

-- Phủ khóa ngoại ma_ticket và phục vụ đọc dòng thời gian theo thứ tự
CREATE INDEX idx_lich_su_phieu_ho_tro_ticket_thoidiem ON lich_su_phieu_ho_tro (ma_ticket, thoi_diem);
CREATE INDEX idx_lich_su_phieu_ho_tro_ma_nguoi_thuc_hien ON lich_su_phieu_ho_tro (ma_nguoi_thuc_hien);

-- Phiếu đã có và có người gửi: thêm bước đầu để dòng thời gian không rỗng
INSERT INTO lich_su_phieu_ho_tro (ma_ticket, trang_thai, thoi_diem, ma_nguoi_thuc_hien)
SELECT p.ma_ticket, 'Chờ tiếp nhận', p.thoi_gian_gui, c.ma_nguoi_dung
FROM phieu_yeu_cau_ho_tro p
JOIN cu_dan c ON c.ma_cu_dan = p.ma_cu_dan
WHERE c.ma_nguoi_dung IS NOT NULL;
