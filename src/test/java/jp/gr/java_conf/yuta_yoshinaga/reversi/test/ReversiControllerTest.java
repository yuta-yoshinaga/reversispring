package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/** The first request of a session must act on the game that the session keeps. */
@SpringBootTest
@AutoConfigureMockMvc
class ReversiControllerTest {

	/** Two players, so no CPU move follows. */
	private static final String SETTING = "{\"mMode\":1,\"mType\":2,\"mPlayer\":1,\"mAssist\":0,\"mGameSpd\":0,"
			+ "\"mEndAnim\":0,\"mMasuCntMenu\":1,\"mMasuCnt\":8,\"mPlayCpuInterVal\":0,\"mPlayDrawInterVal\":0,"
			+ "\"mEndDrawInterVal\":0,\"mEndInterVal\":0,\"mPlayerColor1\":\"#000000\",\"mPlayerColor2\":\"#ffffff\","
			+ "\"mBackGroundColor\":\"#00ff00\",\"mBorderColor\":\"#000000\"}";

	@Autowired
	private MockMvc mvc;

	private MockHttpSession session;

	@BeforeEach
	void newSession() {
		session = new MockHttpSession() {
			/** A real session stays new during its first request; the mock clears the flag before it. */
			@Override
			public void access() {
			}
		};
	}

	@Test
	void setSettingOnNewSessionDrawsAndKeepsTheOpeningBoard() throws Exception {
		assertEquals(openingBoard(), stones(send(post("/set-setting").param("para", SETTING))));
		session.setNew(false);
		assertEquals(boardAfterFirstMove(), stones(play(2, 4)));
	}

	@Test
	void resetOnNewSessionDrawsTheOpeningBoard() throws Exception {
		assertEquals(openingBoard(), stones(send(post("/reset"))));
	}

	/** Without a started game there is no legal move, so the reply is one message. */
	@Test
	void moveOnNewSessionIsAnswered() throws Exception {
		List<String> messages = JsonPath.read(play(2, 4), "$.callbacks.funcs[*].param2");
		assertEquals(java.util.Collections.singletonList("そのマスには置けません。"), messages);
	}

	private String play(int y, int x) throws Exception {
		return send(post("/reversi-play").param("y", String.valueOf(y)).param("x", String.valueOf(x)));
	}

	private String send(MockHttpServletRequestBuilder request) throws Exception {
		byte[] body = mvc.perform(request.session(session)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();
		return new String(body, java.nio.charset.StandardCharsets.UTF_8);
	}

	/** Stones drawn by a reply, as "y,x" to colour. */
	private static Map<String, String> stones(String body) {
		Map<String, String> board = new TreeMap<>();
		List<Map<String, String>> draws = JsonPath.read(body, "$.callbacks.funcs[?(@.func == 'DrawSingle')]");
		for (Map<String, String> draw : draws) {
			if (!"0".equals(draw.get("param3"))) {
				board.put(draw.get("param1") + "," + draw.get("param2"), draw.get("param3"));
			}
		}
		return board;
	}

	private static Map<String, String> openingBoard() {
		Map<String, String> board = new TreeMap<>();
		board.put("3,3", "1");
		board.put("3,4", "2");
		board.put("4,3", "2");
		board.put("4,4", "1");
		return board;
	}

	/** Only the squares that the move changes are drawn. */
	private static Map<String, String> boardAfterFirstMove() {
		Map<String, String> board = new TreeMap<>();
		board.put("2,4", "1");
		board.put("3,4", "1");
		return board;
	}
}
