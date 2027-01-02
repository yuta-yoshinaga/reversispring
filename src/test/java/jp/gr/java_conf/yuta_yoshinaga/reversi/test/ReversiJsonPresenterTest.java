package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import jp.gr.java_conf.yuta_yoshinaga.reversi.adapter.ReversiJsonPresenter;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiEvent;

/// @class ReversiJsonPresenterTest
/// @brief 出来事と応答 JSON の対応の試験
class ReversiJsonPresenterTest {
	@Test void viewMsgDlg() { check(new ReversiEvent.ViewMsgDlg("t", "m"), "ViewMsgDlg", "\"t\"", "\"m\"", "\"\"", "\"\"", "\"\""); }
	@Test void drawSingle() { check(new ReversiEvent.DrawSingle(1, 2, 3, 4, "x"), "DrawSingle", "\"1\"", "\"2\"", "\"3\"", "\"4\"", "\"x\""); }
	@Test void curColMsg() { check(new ReversiEvent.CurColMsg("c"), "CurColMsg", "\"c\"", "\"\"", "\"\"", "\"\"", "\"\""); }
	@Test void curStsMsg() { check(new ReversiEvent.CurStsMsg("s"), "CurStsMsg", "\"s\"", "\"\"", "\"\"", "\"\"", "\"\""); }
	@Test void waitTime() { check(new ReversiEvent.Wait(5), "Wait", "\"5\"", "\"\"", "\"\"", "\"\"", "\"\""); }
	@Test void lastMove() { check(new ReversiEvent.LastMove(-1, 5), "LastMove", "\"-1\"", "\"5\"", "\"\"", "\"\"", "\"\""); }
	@Test void movesWithUndo() { check(new ReversiEvent.Moves("12", true), "Moves", "\"12\"", "\"1\"", "\"\"", "\"\"", "\"\""); }
	@Test void movesWithoutUndo() { check(new ReversiEvent.Moves("", false), "Moves", "\"\"", "\"\"", "\"\"", "\"\"", "\"\""); }
	@Test void gameResult() { check(new ReversiEvent.GameResult(2, 1, 3), "GameResult", "\"2\"", "\"1\"", "\"3\"", "\"\"", "\"\""); }

	@Test void keepsTheOrderOfTheEvents() {
		String json = new ReversiJsonPresenter().output(List.of(new ReversiEvent.Wait(2), new ReversiEvent.Wait(1)));
		assertEquals("{\"auth\":\"[SUCCESS]\",\"callbacks\":{\"funcs\":["
				+ func("Wait", "\"2\"", "\"\"", "\"\"", "\"\"", "\"\"") + ","
				+ func("Wait", "\"1\"", "\"\"", "\"\"", "\"\"", "\"\"") + "]}}", json);
	}

	@Test void unknownCommand() {
		assertEquals("{\"auth\":\"\",\"callbacks\":{\"funcs\":[]}}", new ReversiJsonPresenter().outputUnknown());
	}

	private static void check(ReversiEvent event, String name, String... params) {
		assertEquals("{\"auth\":\"[SUCCESS]\",\"callbacks\":{\"funcs\":[" + func(name, params) + "]}}",
				new ReversiJsonPresenter().output(List.of(event)));
	}

	private static String func(String name, String... params) {
		StringBuilder json = new StringBuilder("{\"func\":\"" + name + "\"");
		for (int i = 0; i < params.length; i++) json.append(",\"param").append(i + 1).append("\":").append(params[i]);
		return json.append("}").toString();
	}
}
