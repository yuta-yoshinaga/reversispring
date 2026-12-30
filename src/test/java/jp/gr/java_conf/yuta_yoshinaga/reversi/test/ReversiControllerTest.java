package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.ReversiController;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import net.arnx.jsonic.JSON;

/** Checks the replies that the shared page of reversigo relies on. */
@SpringBootTest
@AutoConfigureMockMvc
class ReversiControllerTest {
	/** Two players on a 6x6 board, in the form that the shared page sends. */
	private static final String PARA = "{\"mMode\":1,\"mType\":2,\"mPlayer\":1,\"mAssist\":1,\"mGameSpd\":0,\"mEndAnim\":1,"
			+ "\"mMasuCntMenu\":0,\"mMasuCnt\":6,\"mPlayCpuInterVal\":0,\"mPlayDrawInterVal\":0,\"mEndDrawInterVal\":100,"
			+ "\"mEndInterVal\":500,\"mTheme\":\"Cerulean\",\"mPlayerColor1\":\"#000000\",\"mPlayerColor2\":\"#ffffff\","
			+ "\"mBackGroundColor\":\"#00ff00\",\"mBorderColor\":\"#000000\"}";

	@Autowired
	private MockMvc mvc;
	private MockHttpSession session = new MockHttpSession();
	/** What the browser has stored: the value of the game cookie, or null. */
	private String savedGame;
	private boolean https;

	/// フロントコントローラーの応答情報
	private static class Reply {
		int status = 200;
		Cookie cookie;
		String auth;
		List<Map<String, Object>> funcs;

		int count(String func) {
			int count = 0;
			for (Map<String, Object> event : funcs) {
				if (func.equals(event.get("func"))) count++;
			}
			return count;
		}

		String value(String func, int param) {
			for (Map<String, Object> event : funcs) {
				if (func.equals(event.get("func"))) return (String) event.get("param" + param);
			}
			return "";
		}

		Map<String, String> lastMarks() {
			Map<String, String> marks = new HashMap<String, String>();
			for (Map<String, Object> event : funcs) {
				if ("DrawSingle".equals(event.get("func"))) {
					marks.put(event.get("param1") + "," + event.get("param2"), (String) event.get("param4"));
				}
			}
			return marks;
		}

		String stoneAt(String y, String x) {
			for (Map<String, Object> event : funcs) {
				if ("DrawSingle".equals(event.get("func")) && y.equals(event.get("param1")) && x.equals(event.get("param2"))) {
					return (String) event.get("param3");
				}
			}
			return "";
		}

		String dialog() {
			for (Map<String, Object> event : funcs) {
				if ("ViewMsgDlg".equals(event.get("func"))) return (String) event.get("param1");
			}
			return "";
		}
	}

	/** Sends one command. The parameters are names and values in turn. */
	@SuppressWarnings("unchecked")
	private Reply post(String... parameters) throws Exception {
		MockHttpServletRequestBuilder request = MockMvcRequestBuilders.post("/FrontController").session(session).secure(https);
		for (int i = 0; i < parameters.length; i += 2) request.param(parameters[i], parameters[i + 1]);
		if (savedGame != null) request.cookie(new Cookie("other", "1"), new Cookie("reversi-game", savedGame));
		MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
		Reply reply = new Reply();
		reply.status = response.getStatus();
		reply.cookie = response.getCookie("reversi-game");
		if (reply.cookie != null) savedGame = reply.cookie.getMaxAge() == 0 ? null : reply.cookie.getValue();
		Map<String, Object> json = (Map<String, Object>) JSON.decode(response.getContentAsString(StandardCharsets.UTF_8));
		reply.auth = (String) json.get("auth");
		reply.funcs = (List<Map<String, Object>>) ((Map<String, Object>) json.get("callbacks")).get("funcs");
		return reply;
	}

	private void assertRefused(int status, Reply reply) {
		assertEquals(status, reply.status);
		assertEquals("", reply.auth);
		assertEquals(0, reply.funcs.size());
	}

	@Test
	void moveWithoutGameIsConflict() throws Exception {
		assertRefused(409, post("func", "reversiPlay", "y", "1", "x", "2"));
		assertRefused(409, post("func", "reversiPlay", "y", "1", "x", "2"));
		assertNull(session.getAttribute("rvPlay"));
	}

	@Test
	void resetWithoutGameIsConflict() throws Exception {
		assertRefused(409, post("func", "reset"));
		assertRefused(409, post("func", "reset"));
		assertNull(session.getAttribute("rvPlay"));
	}

	@Test
	void setSettingStartsGameWithItsSize() throws Exception {
		Reply reply = post("func", "setSetting", "para", PARA);
		assertEquals(200, reply.status);
		assertEquals("[SUCCESS]", reply.auth);
		Set<String> squares = new HashSet<String>();
		for (Map<String, Object> event : reply.funcs) {
			if ("DrawSingle".equals(event.get("func"))) squares.add(event.get("param1") + "," + event.get("param2"));
		}
		assertEquals(36, squares.size());
	}

	@Test
	void legalMoveIsDrawnAndRepeatIsRefused() throws Exception {
		post("func", "setSetting", "para", PARA);
		Reply move = post("func", "reversiPlay", "y", "1", "x", "3");
		assertEquals(200, move.status);
		assertEquals("[SUCCESS]", move.auth);
		assertEquals("", move.dialog());
		Reply repeat = post("func", "reversiPlay", "y", "1", "x", "3");
		assertEquals(200, repeat.status);
		assertEquals("エラー", repeat.dialog());
	}

	@Test
	void lastMoveAndGameResultEventsUseStringParameters() {
		ReversiController controller = new ReversiController();
		var lastMove = controller.LastMove(-1, 5);
		assertEquals("LastMove", lastMove.getFunc());
		assertEquals("-1", lastMove.getParam1());
		assertEquals("5", lastMove.getParam2());
		var result = controller.GameResult(2, 1, 3);
		assertEquals("GameResult", result.getFunc());
		assertEquals("2", result.getParam1());
		assertEquals("1", result.getParam2());
		assertEquals("3", result.getParam3());
	}

	@Test
	void lastMoveIsIncludedOnStartMoveAndRedraw() throws Exception {
		Reply start = post("func", "setSetting", "para", PARA);
		assertEquals("-1", start.value("LastMove", 1));
		assertEquals("-1", start.value("LastMove", 2));
		Reply move = post("func", "reversiPlay", "y", "1", "x", "3");
		assertEquals("1", move.value("LastMove", 1));
		assertEquals("3", move.value("LastMove", 2));
		Reply redraw = post("func", "redraw");
		assertEquals("1", redraw.value("LastMove", 1));
		assertEquals("3", redraw.value("LastMove", 2));
		Reply continued = post("func", "resume", "para", PARA);
		assertEquals("1", continued.value("LastMove", 1));
		assertEquals("3", continued.value("LastMove", 2));
	}

	@Test
	void resetKeepsTheSettings() throws Exception {
		Reply start = post("func", "setSetting", "para", PARA);
		Reply reset = post("func", "reset");
		assertEquals(200, reset.status);
		assertEquals("[SUCCESS]", reset.auth);
		assertEquals(start.count("DrawSingle"), reset.count("DrawSingle"));
	}

	@Test
	void invalidSettingIsBadRequestAndKeepsTheGame() throws Exception {
		assertRefused(400, post("func", "setSetting", "para", "{"));
		assertRefused(400, post("func", "setSetting"));
		assertNull(session.getAttribute("rvPlay"));
		post("func", "setSetting", "para", PARA);
		assertRefused(400, post("func", "setSetting", "para", "{"));
		assertEquals("", post("func", "reversiPlay", "y", "1", "x", "3").dialog());
	}

	@Test
	void invalidSettingsAreRefusedWithoutChangingTheGame() throws Exception {
		String[] invalid = {
				PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":0"),
				PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":5"),
				PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":21"),
				PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":100"),
				PARA.replace("\"mMode\":1", "\"mMode\":2"),
				PARA.replace("\"mMode\":1", "\"mMode\":-1"),
				PARA.replace("\"mType\":2", "\"mType\":4"),
				PARA.replace("\"mType\":2", "\"mType\":-1"),
				PARA.replace("\"mPlayer\":1", "\"mPlayer\":0"),
				PARA.replace("\"mPlayer\":1", "\"mPlayer\":3")
		};
		for (String para : invalid) {
			post("func", "setSetting", "para", PARA);
			assertRefused(400, post("func", "setSetting", "para", para));
			assertEquals("", post("func", "reversiPlay", "y", "1", "x", "3").dialog());
		}
	}

	@Test
	void validBoardSizeBoundariesAreAccepted() throws Exception {
		for (String para : new String[] { PARA, PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":20") }) {
			assertEquals(200, post("func", "setSetting", "para", para).status);
		}
	}

	@Test
	void invalidCoordinatesShowErrorAndKeepTheGamePlayable() throws Exception {
		String[][] invalidMoves = {
				{ "y", "abc", "x", "3" },
				{ "x", "3" },
				{ "y", "1" },
				{ "y", "99999999999", "x", "3" },
				{ "y", "-1", "x", "3" },
				{ "y", "6", "x", "3" }
		};
		for (String[] move : invalidMoves) {
			post("func", "setSetting", "para", PARA);
			String[] parameters = new String[move.length + 2];
			parameters[0] = "func";
			parameters[1] = "reversiPlay";
			System.arraycopy(move, 0, parameters, 2, move.length);
			Reply invalid = post(parameters);
			assertEquals(200, invalid.status);
			assertEquals("エラー", invalid.dialog());
			assertEquals("", post("func", "reversiPlay", "y", "1", "x", "3").dialog());
		}
		post("func", "setSetting", "para", PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":20"));
		Reply outside20 = post("func", "reversiPlay", "y", "20", "x", "3");
		assertEquals(200, outside20.status);
		assertEquals("エラー", outside20.dialog());
		assertEquals("", post("func", "reversiPlay", "y", "8", "x", "10").dialog());
	}

	@Test
	void resumeStartsNewGameWithoutGameAndContinuesMatchingGame() throws Exception {
		Reply start = post("func", "resume", "para", PARA);
		assertEquals("プレイヤー1の番です ", start.value("CurColMsg", 1));
		post("func", "reversiPlay", "y", "1", "x", "3");
		Reply resumed = post("func", "resume", "para", PARA);
		assertEquals("プレイヤー2の番です ", resumed.value("CurColMsg", 1));
		assertEquals("1", resumed.stoneAt("1", "3"));
	}

	/** The first visit sends resume with the default settings, which equal those of an unstarted game. */
	@Test
	void resumeWithDefaultSettingsStartsAPlayableGame() throws Exception {
		String para = PARA.replace("\"mMode\":1", "\"mMode\":0").replace("\"mMasuCnt\":6", "\"mMasuCnt\":8");
		Reply start = post("func", "resume", "para", para);
		assertEquals(64, start.lastMarks().size());
		assertEquals("あなたはプレイヤー1です ", start.value("CurColMsg", 1));
		assertEquals("1", start.stoneAt("3", "3"));
		assertEquals("", post("func", "reversiPlay", "y", "2", "x", "4").dialog());
	}

	@Test
	void resumeStartsNewGameWhenGameIdentityChanges() throws Exception {
		String[] changed = {
				PARA.replace("\"mMode\":1", "\"mMode\":0"),
				PARA.replace("\"mType\":2", "\"mType\":1"),
				PARA.replace("\"mPlayer\":1", "\"mPlayer\":2"),
				PARA.replace("\"mMasuCnt\":6", "\"mMasuCnt\":8")
		};
		for (String para : changed) {
			post("func", "setSetting", "para", PARA);
			post("func", "reversiPlay", "y", "1", "x", "3");
			Reply resumed = post("func", "resume", "para", para);
			assertEquals("0", resumed.stoneAt("1", "3"));
		}
	}

	@Test
	void resumeAndRedrawKeepAssistMarksOff() throws Exception {
		String para = PARA.replace("\"mAssist\":1", "\"mAssist\":0");
		post("func", "setSetting", "para", PARA);
		assertEquals("1", post("func", "reversiPlay", "y", "1", "x", "3").stoneAt("1", "3"));
		for (Reply reply : new Reply[] { post("func", "resume", "para", para), post("func", "redraw") }) {
			assertEquals(36, reply.lastMarks().size());
			assertEquals("1", reply.stoneAt("1", "3"));
			for (String mark : reply.lastMarks().values()) assertEquals("0", mark);
		}
	}

	@Test
	void endedGameCannotResumeAndRedrawSendsOneResultWithoutMarks() throws Exception {
		post("func", "setSetting", "para", PARA);
		ReversiPlay play = (ReversiPlay) session.getAttribute("rvPlay");
		play.setmGameEndSts(1);
		Reply resumed = post("func", "resume", "para", PARA);
		assertEquals("プレイヤー1の番です ", resumed.value("CurColMsg", 1));
		play = (ReversiPlay) session.getAttribute("rvPlay");
		play.setmGameEndSts(1);
		Reply redrawn = post("func", "redraw");
		assertEquals(1, redrawn.count("ViewMsgDlg"));
		assertEquals("ゲーム終了", redrawn.dialog());
		assertEquals(36, redrawn.lastMarks().size());
		for (String mark : redrawn.lastMarks().values()) assertEquals("0", mark);
	}

	@Test
	void invalidResumeKeepsTheCurrentGame() throws Exception {
		post("func", "setSetting", "para", PARA);
		post("func", "reversiPlay", "y", "1", "x", "3");
		assertRefused(400, post("func", "resume", "para", "{"));
		assertEquals("", post("func", "reversiPlay", "y", "1", "x", "2").dialog());
	}

	@Test
	void redrawConflictsWithoutGameAndRedrawsWithoutChangingIt() throws Exception {
		assertRefused(409, post("func", "redraw"));
		post("func", "setSetting", "para", PARA);
		post("func", "reversiPlay", "y", "1", "x", "3");
		Reply redrawn = post("func", "redraw");
		assertEquals(36, redrawn.lastMarks().size());
		assertEquals("プレイヤー2の番です ", redrawn.value("CurColMsg", 1));
		assertEquals("", post("func", "reversiPlay", "y", "1", "x", "2").dialog());
	}

	@Test
	void undoConflictsWithoutGameAndRestoresPreviousTurn() throws Exception {
		assertRefused(409, post("func", "undo"));
		post("func", "setSetting", "para", PARA);
		post("func", "reversiPlay", "y", "1", "x", "3");
		Reply undone = post("func", "undo");
		assertEquals("", undone.value("Moves", 1));
		assertEquals("", undone.value("Moves", 2));
		assertEquals("プレイヤー1の番です ", undone.value("CurColMsg", 1));
	}

	@Test
	void unknownCommandDoesNothing() throws Exception {
		assertRefused(200, post("func", "notACommand"));
		assertRefused(200, post());
		assertNull(session.getAttribute("rvPlay"));
	}

	@Test
	void browsersCheckTheFiles() throws Exception {
		for (String path : new String[] { "/index.html", "/js/func.js" }) {
			MockHttpServletResponse response = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn().getResponse();
			assertEquals(200, response.getStatus());
			assertEquals("no-cache", response.getHeader("Cache-Control"));
		}
	}

	@Test
	void secureHeadersAreSetOnPagesAndCommands() throws Exception {
		for (String path : new String[] { "/", "/js/func.js" }) {
			MockHttpServletResponse response = mvc.perform(MockMvcRequestBuilders.get(path)).andReturn().getResponse();
			assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
			assertEquals("same-origin", response.getHeader("Referrer-Policy"));
		}
		MockHttpServletResponse success = mvc.perform(MockMvcRequestBuilders.post("/FrontController").session(session)
				.param("func", "setSetting").param("para", PARA)).andReturn().getResponse();
		assertEquals(200, success.getStatus());
		assertEquals("nosniff", success.getHeader("X-Content-Type-Options"));
		assertEquals("same-origin", success.getHeader("Referrer-Policy"));
		MockHttpServletResponse forbidden = mvc.perform(MockMvcRequestBuilders.post("/FrontController").session(session)
				.header("Sec-Fetch-Site", "cross-site").param("func", "setSetting").param("para", PARA)).andReturn().getResponse();
		assertEquals(403, forbidden.getStatus());
		assertEquals("nosniff", forbidden.getHeader("X-Content-Type-Options"));
		assertEquals("same-origin", forbidden.getHeader("Referrer-Policy"));
	}

	@Test
	void commandsFromOtherSitesAreForbidden() throws Exception {
		post("func", "setSetting", "para", PARA);
		Object game = session.getAttribute("rvPlay");
		MockHttpServletResponse response = mvc.perform(MockMvcRequestBuilders.post("/FrontController").session(session)
				.header("Sec-Fetch-Site", "cross-site").param("func", "setSetting").param("para", PARA)).andReturn().getResponse();
		assertEquals(403, response.getStatus());
		assertEquals("", response.getContentAsString());
		assertSame(game, session.getAttribute("rvPlay"));
	}

	/** Two tabs share one game, so a command must wait for the one before it. */
	@Test
	void commandsOfOneGameRunOneAtATime() throws Exception {
		post("func", "setSetting", "para", PARA);
		for (String func : new String[] { "setSetting", "resume", "redraw", "undo", "reset", "reversiPlay" }) {
			FutureTask<Reply> command = new FutureTask<>(() -> post("func", func, "para", PARA, "y", "1", "x", "3"));
			Thread thread = new Thread(command);
			synchronized (session.getAttribute("rvPlay")) {
				thread.start();
				long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
				while (thread.getState() != Thread.State.BLOCKED && thread.isAlive() && System.nanoTime() < deadline) Thread.sleep(1);
				assertEquals(Thread.State.BLOCKED, thread.getState(), func);
			}
			assertEquals("[SUCCESS]", command.get(10, TimeUnit.SECONDS).auth, func);
		}
	}

	/** A restart loses the sessions, but not the cookies of the browser. */
	private void restartServer() {
		session = new MockHttpSession();
	}

	@Test
	void gameContinuesAfterARestart() throws Exception {
		post("func", "setSetting", "para", PARA);
		post("func", "reversiPlay", "y", "1", "x", "3");
		List<Map<String, Object>> before = post("func", "redraw").funcs;
		restartServer();
		assertEquals(before, post("func", "redraw").funcs);
		restartServer();
		assertEquals(before, post("func", "resume", "para", PARA).funcs);
		restartServer();
		assertEquals("1d2 2c2", post("func", "reversiPlay", "y", "1", "x", "2").value("Moves", 1));
		restartServer();
		assertEquals("1d2", post("func", "undo").value("Moves", 1));
		restartServer();
		assertEquals("", post("func", "reset").value("Moves", 1));
	}

	@Test
	void damagedCookieIsLikeNoGame() throws Exception {
		for (String value : new String[] { "", "damaged", "2.1.2.1.1.0.1.6.0.00" }) {
			savedGame = value;
			for (String func : new String[] { "redraw", "undo", "reset", "reversiPlay" }) {
				Reply reply = post("func", func, "y", "1", "x", "3");
				assertRefused(409, reply);
				assertEquals(null, reply.cookie);
			}
		}
		assertEquals("", post("func", "resume", "para", PARA).value("Moves", 1));
	}

	@Test
	void theGameOfTheSessionIsPreferredToTheCookie() throws Exception {
		post("func", "setSetting", "para", PARA);
		post("func", "reversiPlay", "y", "1", "x", "3");
		savedGame = "2.1.2.1.1.0.1.8.0.";
		assertEquals("1d2", post("func", "redraw").value("Moves", 1));
	}

	@Test
	void gameCookieIsProtected() throws Exception {
		Cookie cookie = post("func", "setSetting", "para", PARA).cookie;
		assertEquals("2.1.2.1.1.0.1.6.0.", cookie.getValue());
		assertEquals("/FrontController", cookie.getPath());
		assertEquals(2592000, cookie.getMaxAge());
		assertEquals(true, cookie.isHttpOnly());
		assertEquals("Lax", cookie.getAttribute("SameSite"));
		assertEquals(false, cookie.getSecure());
		https = true;
		assertEquals(true, post("func", "redraw").cookie.getSecure());
	}

	@Test
	void refusedAndUnknownCommandsDoNotWriteTheCookie() throws Exception {
		assertEquals(null, post("func", "setSetting", "para", "{").cookie);
		assertEquals(null, post("func", "redraw").cookie);
		post("func", "setSetting", "para", PARA);
		assertEquals(null, post("func", "setSetting", "para", "{").cookie);
		assertEquals(null, post("func", "notACommand").cookie);
	}

	@Test
	void theEndOfTheGameRemovesTheCookie() throws Exception {
		Reply reply = post("func", "setSetting", "para", PARA);
		while (reply.count("GameResult") == 0) {
			String[] square = reply.lastMarks().entrySet().stream().filter(e -> !"0".equals(e.getValue())).findFirst().orElseThrow().getKey().split(",");
			post("func", "reversiPlay", "y", square[0], "x", square[1]);
			reply = post("func", "redraw");
		}
		assertEquals(0, reply.cookie.getMaxAge());
		assertEquals("", reply.cookie.getValue());
		restartServer();
		assertRefused(409, post("func", "redraw"));
	}
}
