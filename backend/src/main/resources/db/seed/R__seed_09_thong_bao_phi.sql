-- Dữ liệu mẫu thông báo phí và giao dịch nộp tiền (spec 0025, AC-12). Chạy lại an toàn: thông báo nhận dạng theo
-- (ma_can_ho, ky_tinh_phi), dòng chi tiết theo (ma_thong_bao_phi, thu_tu), giao dịch theo ma_tham_chieu_hoa_don.
-- Ngày cố định: so_tien_da_thu bằng tổng giao dịch 'Thành công', du_no_con_lai = tong_tien_phai_thu - so_tien_da_thu.

INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, ngay_phat_hanh, han_thanh_toan, tong_tien_phai_thu,
                           so_tien_da_thu, du_no_con_lai, trang_thai_phat_hanh, trang_thai_thanh_toan, tinh_luc,
                           phat_hanh_luc, ma_ke_toan_phat_hanh)
SELECT v.ma_can_ho, kt.ma_nv, v.ky, CAST(v.phat_hanh AS date), CAST(v.han AS date), 604000, v.da_thu, 604000 - v.da_thu,
       v.tt_phat_hanh, v.tt_thanh_toan, CAST(v.tinh_luc AS timestamptz),
       CASE WHEN v.phat_hanh IS NOT NULL
            THEN (CAST(v.phat_hanh AS date) + time '08:00') AT TIME ZONE 'Asia/Ho_Chi_Minh' END,
       CASE WHEN v.phat_hanh IS NOT NULL THEN kt.ma_nv END
FROM (VALUES
    ('A-0101', '2026-03', '2026-04-01', '2026-04-15', 604000, 'Đã phát hành', 'Đã thanh toán',
     '2026-04-01 08:00:00+07'),
    ('A-0101', '2026-04', '2026-05-01', '2026-05-15', 300000, 'Đã phát hành', 'Đã thanh toán một phần',
     '2026-05-01 08:00:00+07'),
    ('A-0201', '2026-03', '2026-04-01', '2026-04-15', 0, 'Gửi thông báo thất bại', 'Chưa thanh toán',
     '2026-04-01 08:00:00+07'),
    ('A-0201', '2026-04', NULL, '2026-05-15', 0, 'Bản nháp', 'Chưa thanh toán', '2026-05-01 08:00:00+07')
) AS v(ma_can_ho, ky, phat_hanh, han, da_thu, tt_phat_hanh, tt_thanh_toan, tinh_luc)
CROSS JOIN (
    SELECT k.ma_nv FROM ke_toan k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000004'
) kt
WHERE NOT EXISTS (
    SELECT 1 FROM thong_bao_phi t WHERE t.ma_can_ho = v.ma_can_ho AND t.ky_tinh_phi = v.ky
);

-- Mỗi thông báo một dòng phí quản lý 75,50 m² x 8.000 đ, theo bản biểu phí hiệu lực 2026-01-01.
INSERT INTO chi_tiet_khoan_phi (ma_thong_bao_phi, ma_bieu_phi, ten_khoan_muc, so_luong_tieu_thu, don_gia_ap_dung,
                                thanh_tien, khoan_phi, bac, thu_tu, ghi_chu)
SELECT t.ma_thong_bao_phi, b.ma_bieu_phi, 'Phí quản lý', 75.50, 8000, 604000, 'PHI_QUAN_LY', NULL, 1, NULL
FROM thong_bao_phi t
JOIN bieu_phi_dich_vu b ON b.loai_dich_vu = 'Phí quản lý' AND b.ngay_hieu_luc = DATE '2026-01-01'
                       AND b.trang_thai_hieu_luc = 'Đã ban hành'
WHERE (t.ma_can_ho, t.ky_tinh_phi) IN (('A-0101', '2026-03'), ('A-0101', '2026-04'), ('A-0201', '2026-03'),
                                       ('A-0201', '2026-04'))
  AND NOT EXISTS (
    SELECT 1 FROM chi_tiet_khoan_phi c WHERE c.ma_thong_bao_phi = t.ma_thong_bao_phi AND c.thu_tu = 1
);

-- Giao dịch nộp tiền (spec 0027, AC-19). Người nộp ở A-0101 là 0900000006, ở A-0201 là 0900000007. Dòng 'Khớp'
-- do kế toán 0900000004 đối soát sau giao dịch 1 giờ. Tiền mặt có số phiếu PT9xxxxxxx, người thu là kế toán
-- 0900000004 và khóa yêu cầu cố định; nhận dạng theo (ma_tham_chieu_hoa_don, ma_thong_bao_phi).
INSERT INTO giao_dich_thanh_toan (ma_thong_bao_phi, ma_cu_dan, ma_ke_toan_doi_soat, ma_tham_chieu_hoa_don,
                                  phuong_thuc_thanh_toan, so_tien_giao_dich, thoi_gian_giao_dich,
                                  trang_thai_giao_dich, ket_qua_doi_soat, thoi_gian_doi_soat, ma_ke_toan_thu,
                                  ma_yeu_cau_thu)
SELECT t.ma_thong_bao_phi, c.ma_cu_dan, CASE WHEN v.doi_soat = 'Khớp' THEN kt.ma_nv END, v.tham_chieu,
       v.phuong_thuc, v.so_tien, CAST(v.luc AS timestamptz), v.trang_thai, v.doi_soat,
       CASE WHEN v.doi_soat = 'Khớp' THEN CAST(v.luc AS timestamptz) + INTERVAL '1 hour' END,
       CASE WHEN v.phuong_thuc = 'Tiền mặt' THEN kt.ma_nv END, CAST(v.yeu_cau AS uuid)
FROM (VALUES
    ('PT90000001', 'A-0101', '2026-03', '0900000006', 'Tiền mặt', 604000, '2026-04-10 09:00:00+07',
     'Thành công', 'Khớp', '5a1c0f10-0000-4000-8000-000000000001'),
    ('SEED-GD-002', 'A-0101', '2026-04', '0900000006', 'Chuyển khoản', 604000, '2026-05-05 20:00:00+07',
     'Thất bại', 'Chờ đối soát', NULL),
    ('PT90000002', 'A-0101', '2026-04', '0900000006', 'Tiền mặt', 300000, '2026-05-10 09:00:00+07',
     'Thành công', 'Khớp', '5a1c0f10-0000-4000-8000-000000000002'),
    ('SEED-GD-004', 'A-0201', '2026-03', '0900000007', 'Chuyển khoản', 604000, '2026-04-20 20:00:00+07',
     'Đang xác minh', 'Chờ đối soát', NULL),
    ('PT90000003', 'A-0101', '2026-04', '0900000006', 'Tiền mặt', 100000, '2026-05-12 09:00:00+07',
     'Đang xác minh', 'Chờ đối soát', '5a1c0f10-0000-4000-8000-000000000003')
) AS v(tham_chieu, ma_can_ho, ky, sdt, phuong_thuc, so_tien, luc, trang_thai, doi_soat, yeu_cau)
JOIN thong_bao_phi t ON t.ma_can_ho = v.ma_can_ho AND t.ky_tinh_phi = v.ky
JOIN nguoi_dung_he_thong n ON n.so_dien_thoai = v.sdt
JOIN cu_dan c ON c.ma_nguoi_dung = n.ma_nguoi_dung
CROSS JOIN (
    SELECT k.ma_nv FROM ke_toan k
    JOIN nguoi_dung_he_thong nk ON nk.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE nk.so_dien_thoai = '0900000004'
) kt
WHERE NOT EXISTS (
    SELECT 1 FROM giao_dich_thanh_toan g
    WHERE g.ma_tham_chieu_hoa_don = v.tham_chieu AND g.ma_thong_bao_phi = t.ma_thong_bao_phi
);

-- Chuyển khoản chưa gắn được thông báo nào: đối soát xếp vào 'Không tìm thấy hóa đơn'.
INSERT INTO giao_dich_thanh_toan (ma_thong_bao_phi, ma_cu_dan, ma_tham_chieu_hoa_don, phuong_thuc_thanh_toan,
                                  so_tien_giao_dich, thoi_gian_giao_dich, trang_thai_giao_dich, ket_qua_doi_soat)
SELECT NULL, c.ma_cu_dan, 'SEED-GD-005', 'Chuyển khoản', 250000, TIMESTAMPTZ '2026-05-14 20:00:00+07',
       'Đang xác minh', 'Chờ đối soát'
FROM nguoi_dung_he_thong n
JOIN cu_dan c ON c.ma_nguoi_dung = n.ma_nguoi_dung
WHERE n.so_dien_thoai = '0900000007'
  AND NOT EXISTS (SELECT 1 FROM giao_dich_thanh_toan g WHERE g.ma_tham_chieu_hoa_don = 'SEED-GD-005');
