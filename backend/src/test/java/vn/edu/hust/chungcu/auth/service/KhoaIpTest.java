package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Chuẩn hóa khóa IP (spec 0030, AC-9). */
class KhoaIpTest {

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			203.0.113.7|203.0.113.7
			::ffff:203.0.113.7|203.0.113.7
			2001:db8:1:2:3:4:5:6|2001:db8:1:2:0:0:0:0/64
			2001:db8:1:2::9|2001:db8:1:2:0:0:0:0/64
			::1|0:0:0:0:0:0:0:0/64
			fe80::1%eth0|fe80:0:0:0:0:0:0:0/64
			abc|0.0.0.0
			''|0.0.0.0
			""")
	void chuanHoa(String vao, String khoa) {
		assertThat(KhoaIp.tu(vao.equals("''") ? "" : vao)).isEqualTo(khoa);
	}

	@org.junit.jupiter.api.Test
	void nullDungKhoaKhongRo() {
		assertThat(KhoaIp.tu(null)).isEqualTo("0.0.0.0");
	}

}
