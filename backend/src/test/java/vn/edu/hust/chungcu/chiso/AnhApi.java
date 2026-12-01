package vn.edu.hust.chungcu.chiso;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** Tải ảnh đồng hồ trong test (spec 0021). */
final class AnhApi {

	static final String DUONG_DAN = "/api/v1/meter-readings/photos";

	/** Đủ byte đầu để được nhận là JPEG. */
	static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1,
			2, 3 };

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final MockMvc mockMvc;

	AnhApi(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	ResultActions tai(String token, MockMultipartFile tep) throws Exception {
		return this.mockMvc.perform(multipart(DUONG_DAN).file(tep)
			.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token)));
	}

	/** Tải một ảnh JPEG hợp lệ, trả {@code maTep}. */
	String maTep(String token) throws Exception {
		String body = tai(token, tep("dong-ho.jpg", JPEG)).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JSON.readTree(body).get("data").get("maTep").asString();
	}

	static MockMultipartFile tep(String ten, byte[] noiDung) {
		return new MockMultipartFile("tep", ten, "image/jpeg", noiDung);
	}

}
