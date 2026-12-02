-- Dữ liệu mẫu thanh toán trực tuyến (spec 0028, AC-18). Một yêu cầu cổng TT90000001 'Đã thanh toán' cho thông
-- báo thu được mới nhất của A-0101 còn có thể thu, kèm giao dịch cổng 'Đang xác minh' cùng số tiền, người nộp
-- 0900000006. Có thể thu tính sau các dòng PT và SEED-GD-* đã có. Chạy lại an toàn: bỏ qua khi đã có tham chiếu
-- TT90000001; không có thông báo nào như vậy thì không chèn gì. Mã TT9xxxxxxx nằm ngoài vùng của sequence.
WITH tb AS (
    SELECT t.ma_thong_bao_phi,
           t.du_no_con_lai - COALESCE((SELECT SUM(g.so_tien_giao_dich) FROM giao_dich_thanh_toan g
                                       WHERE g.ma_thong_bao_phi = t.ma_thong_bao_phi
                                         AND g.trang_thai_giao_dich = 'Đang xác minh'), 0) AS co_the_thu
    FROM thong_bao_phi t
    WHERE t.ma_can_ho = 'A-0101' AND t.trang_thai_phat_hanh <> 'Bản nháp' AND t.tong_tien_phai_thu > 0
      AND NOT EXISTS (SELECT 1 FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = 'TT90000001')
      AND NOT EXISTS (SELECT 1 FROM yeu_cau_thanh_toan_cong WHERE ma_yeu_cau = 'TT90000001')
),
chon AS (
    SELECT tb.ma_thong_bao_phi, tb.co_the_thu, cd.ma_cu_dan
    FROM tb
    JOIN thong_bao_phi t ON t.ma_thong_bao_phi = tb.ma_thong_bao_phi
    CROSS JOIN (SELECT c.ma_cu_dan FROM cu_dan c
                JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
                WHERE n.so_dien_thoai = '0900000006') cd
    WHERE tb.co_the_thu > 0
    ORDER BY t.ky_tinh_phi DESC
    LIMIT 1
),
gd AS (
    INSERT INTO giao_dich_thanh_toan (ma_thong_bao_phi, ma_cu_dan, ma_tham_chieu_hoa_don, phuong_thuc_thanh_toan,
                                      so_tien_giao_dich, thoi_gian_giao_dich, trang_thai_giao_dich, ket_qua_doi_soat)
    SELECT ma_thong_bao_phi, ma_cu_dan, 'TT90000001', 'Trực tuyến (Cổng thanh toán)', co_the_thu,
           TIMESTAMPTZ '2026-05-20 21:05:00+07', 'Đang xác minh', 'Chờ đối soát'
    FROM chon
    RETURNING ma_giao_dich, ma_thong_bao_phi, ma_cu_dan, so_tien_giao_dich
)
INSERT INTO yeu_cau_thanh_toan_cong (ma_yeu_cau, ma_thong_bao_phi, ma_cu_dan, so_tien, tao_luc, het_han_luc, trang_thai,
                                     url_thanh_toan, ma_giao_dich, ma_phan_hoi_cong, ma_giao_dich_cong, ngan_hang,
                                     phan_hoi_luc, tham_so_phan_hoi)
SELECT 'TT90000001', gd.ma_thong_bao_phi, gd.ma_cu_dan, gd.so_tien_giao_dich, TIMESTAMPTZ '2026-05-20 21:00:00+07',
       TIMESTAMPTZ '2026-05-20 21:15:00+07', 'Đã thanh toán',
       'http://localhost:3000/thanh-toan/gia-lap?maYeuCau=TT90000001', gd.ma_giao_dich, '00', '90000001', 'GIALAP',
       TIMESTAMPTZ '2026-05-20 21:05:00+07',
       jsonb_build_object('vnp_TxnRef', 'TT90000001', 'vnp_ResponseCode', '00', 'vnp_TransactionStatus', '00',
                          'vnp_TransactionNo', '90000001', 'vnp_BankCode', 'GIALAP', 'vnp_PayDate', '20260520210500',
                          'vnp_Amount', (gd.so_tien_giao_dich * 100)::bigint::text, 'vnp_TmnCode', 'GIALAP01')
FROM gd;
