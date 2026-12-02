-- Dữ liệu mẫu biểu phí dịch vụ (spec 0023, AC-12). Giá là số mô phỏng, không phải giá chính thức.
-- Chạy lại an toàn: ma_bieu_phi sinh từ sequence nên nhận dạng dòng theo khóa nghiệp vụ
-- (loai_dich_vu, loai_phuong_tien, ngay_hieu_luc, trang_thai_hieu_luc). ban_hanh_luc cố định,
-- không dựa vào DEFAULT now(), để dữ liệu mẫu giống nhau giữa các lần nạp.

INSERT INTO bieu_phi_dich_vu (ma_ke_toan_cau_hinh, ten_bieu_phi, loai_dich_vu, loai_phuong_tien, don_gia_dinh_muc,
                              don_vi_tinh, ngay_hieu_luc, trang_thai_hieu_luc, can_cu, ban_hanh_luc,
                              ly_do_huy, huy_luc, ma_ke_toan_huy)
SELECT kt.ma_nv, v.ten, v.loai, CAST(v.phuong_tien AS varchar), CAST(v.don_gia AS numeric), v.don_vi,
       CAST(v.ngay AS date), v.trang_thai, 'Dữ liệu mẫu', CAST(v.ban_hanh AS timestamptz),
       CAST(v.ly_do_huy AS varchar), CAST(v.huy_luc AS timestamptz),
       CASE WHEN v.trang_thai = 'Đã hủy' THEN kt.ma_nv END
FROM (VALUES
    ('Phí quản lý', 'Phí quản lý', NULL, '8000', 'm²', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Phí gửi xe ô tô', 'Gửi xe', 'Ô tô', '1200000', 'xe', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Phí gửi xe máy', 'Gửi xe', 'Xe máy', '100000', 'xe', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Phí gửi xe máy điện', 'Gửi xe', 'Xe máy điện', '100000', 'xe', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Phí gửi xe đạp', 'Gửi xe', 'Xe đạp', '0', 'xe', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Điện sinh hoạt', 'Điện', NULL, NULL, 'kWh', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Nước sinh hoạt', 'Nước', NULL, NULL, 'm³', '2026-01-01', 'Đã ban hành', '2025-12-20 09:00:00+07', NULL, NULL),
    ('Phí quản lý', 'Phí quản lý', NULL, '9000', 'm²', '2027-01-01', 'Đã ban hành', '2026-11-20 09:00:00+07', NULL, NULL),
    ('Phí gửi xe máy', 'Gửi xe', 'Xe máy', '120000', 'xe', '2027-02-01', 'Đã hủy', '2026-11-20 09:00:00+07',
     'Nhập nhầm tháng (dữ liệu mẫu)', '2026-11-25 10:00:00+07')
) AS v(ten, loai, phuong_tien, don_gia, don_vi, ngay, trang_thai, ban_hanh, ly_do_huy, huy_luc)
CROSS JOIN (
    SELECT k.ma_nv FROM ke_toan k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000004'
) kt
WHERE NOT EXISTS (
    SELECT 1 FROM bieu_phi_dich_vu b
    WHERE b.loai_dich_vu = v.loai
      AND b.loai_phuong_tien IS NOT DISTINCT FROM CAST(v.phuong_tien AS varchar)
      AND b.ngay_hieu_luc = CAST(v.ngay AS date)
      AND b.trang_thai_hieu_luc = v.trang_thai
);

-- Bậc giá của điện (6 bậc) và nước (4 bậc) của bản 2026-01-01; tra mã phiên bản theo cùng khóa nghiệp vụ.
INSERT INTO bac_gia_bieu_phi (ma_bieu_phi, thu_tu, den_muc, don_gia)
SELECT b.ma_bieu_phi, t.thu_tu, CAST(t.den_muc AS integer), t.don_gia
FROM (VALUES
    ('Điện', 1, '50', 1900), ('Điện', 2, '100', 2000), ('Điện', 3, '200', 2300), ('Điện', 4, '300', 2900),
    ('Điện', 5, '400', 3250), ('Điện', 6, NULL, 3350),
    ('Nước', 1, '10', 9000), ('Nước', 2, '20', 11000), ('Nước', 3, '30', 17000), ('Nước', 4, NULL, 29000)
) AS t(loai, thu_tu, den_muc, don_gia)
JOIN bieu_phi_dich_vu b ON b.loai_dich_vu = t.loai AND b.loai_phuong_tien IS NULL
                       AND b.ngay_hieu_luc = DATE '2026-01-01' AND b.trang_thai_hieu_luc = 'Đã ban hành'
WHERE NOT EXISTS (
    SELECT 1 FROM bac_gia_bieu_phi x WHERE x.ma_bieu_phi = b.ma_bieu_phi AND x.thu_tu = t.thu_tu
);
