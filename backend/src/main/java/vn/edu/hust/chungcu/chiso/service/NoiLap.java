package vn.edu.hust.chungcu.chiso.service;

import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;

/** Nơi lắp đã tra: tòa chứa nó và khu vực dùng chung ({@code null} khi là căn hộ). */
record NoiLap(String maToaNha, KhuVucViTri khuVuc) {
}
