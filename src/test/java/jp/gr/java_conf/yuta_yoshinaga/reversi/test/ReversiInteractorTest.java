package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiEvent;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;
import jp.gr.java_conf.yuta_yoshinaga.reversi.usecase.ReversiInteractor;
import jp.gr.java_conf.yuta_yoshinaga.reversi.usecase.ReversiPresenter;

/// @brief 対局操作の試験
/// @class ReversiInteractorTest
class ReversiInteractorTest {
	/// @brief 出来事を受け取る偽物の出力先
	private static class FakePresenter implements ReversiPresenter {
		private List<ReversiEvent> received = List.of();	//!< 受け取った出来事
		/// @brief 渡された出来事をそのまま記録
		/// @param[in] events 出来事一覧
		/// @return 固定応答
		@Override public String output(List<ReversiEvent> events) {
			received = events;
			return "response";
		}
		/// @brief 未知命令の応答を返す
		/// @return 固定応答
		@Override public String outputUnknown() { return "unknown"; }
		/// @brief 最後に受け取った出来事を返す
		/// @return 出来事一覧
		private List<ReversiEvent> received() { return received; }
	}

	/// @brief 有効な対局設定を作る
	/// @return 対局設定
	private ReversiSetting setting() {
		ReversiSetting value = new ReversiSetting();
		value.setmMode(ReversiConst.DEF_MODE_TWO);
		value.setmType(ReversiConst.DEF_TYPE_NOR);
		value.setmPlayer(ReversiConst.REVERSI_STS_BLACK);
		value.setmAssist(ReversiConst.DEF_ASSIST_OFF);
		value.setmGameSpd(ReversiConst.DEF_GAME_SPD_MID);
		value.setmEndAnim(ReversiConst.DEF_END_ANIM_OFF);
		value.setmMasuCnt(ReversiConst.DEF_MASU_CNT_8_VAL);
		value.setmEndDrawInterVal(0);
		value.setmEndInterVal(0);
		return value;
	}

	/// @brief 初期設定で盤面と空の手順を出力
	@Test void setSettingDrawsBoardAndEmptyMoves() {
		ReversiPlay play = new ReversiPlay();
		FakePresenter presenter = new FakePresenter();
		assertEquals("response", new ReversiInteractor(play, presenter).setSetting(setting()));
		assertTrue(presenter.received().stream().anyMatch(ReversiEvent.DrawSingle.class::isInstance));
		assertEquals("", moves(presenter.received()));
	}

	/// @brief 続行できる resume は手順を残す
	@Test void resumeKeepsExistingMoves() {
		ReversiPlay play = startedGame();
		play.play(2, 4);
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).resume(setting());
		assertFalse(moves(presenter.received()).isEmpty());
	}

	/// @brief 盤面サイズが違う resume は新規開始
	@Test void resumeWithDifferentBoardSizeStartsNewGame() {
		ReversiPlay play = startedGame();
		play.play(2, 4);
		ReversiSetting different = setting();
		different.setmMasuCnt(6);
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).resume(different);
		assertEquals("", moves(presenter.received()));
		assertEquals(6, play.getmSetting().getmMasuCnt());
	}

	/// @brief 未開始対局の resume は新規設定と同じ出来事
	@Test void resumeStartsAGameThatHasNotStarted() {
		ReversiPlay resumePlay = new ReversiPlay();
		ReversiPlay settingPlay = new ReversiPlay();
		FakePresenter resumePresenter = new FakePresenter();
		FakePresenter settingPresenter = new FakePresenter();
		new ReversiInteractor(resumePlay, resumePresenter).resume(new ReversiPlay().getmSetting());
		new ReversiInteractor(settingPlay, settingPresenter).setSetting(new ReversiPlay().getmSetting());
		assertEquals(settingPresenter.received(), resumePresenter.received());
	}

	/// @brief play は手順に着手を記録
	@Test void playRecordsMove() {
		ReversiPlay play = startedGame();
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).play(2, 4);
		assertEquals("1e3", moves(presenter.received()));
	}

	/// @brief undo は手順から着手を戻す
	@Test void undoRemovesMove() {
		ReversiPlay play = startedGame();
		play.play(2, 4);
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).undo();
		assertEquals("", moves(presenter.received()));
	}

	/// @brief reset は手順を消す
	@Test void resetClearsMoves() {
		ReversiPlay play = startedGame();
		play.play(2, 4);
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).reset();
		assertEquals("", moves(presenter.received()));
	}

	/// @brief redraw は手順を変えない
	@Test void redrawKeepsMoves() {
		ReversiPlay play = startedGame();
		play.play(2, 4);
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).redraw();
		assertEquals("1e3", moves(presenter.received()));
	}

	/// @brief 操作前に残った出来事は出力しない
	@Test void discardsPendingEventsBeforeAction() {
		ReversiPlay play = new ReversiPlay();
		play.reset();
		play.setmPlayLock(0);
		play.reversiPlay(0, 0);
		FakePresenter presenter = new FakePresenter();
		new ReversiInteractor(play, presenter).setSetting(setting());
		assertFalse(presenter.received().stream().anyMatch(event -> event instanceof ReversiEvent.ViewMsgDlg dialog && dialog.msg().contains("そのマスには置けません")));
	}

	/// @brief セッションに保存して読み直した対局も、同じ盤を出力する
	@Test void savedGameContinues() throws Exception {
		ReversiPlay play = startedGame();
		play.play(2, 4);
		ByteArrayOutputStream saved = new ByteArrayOutputStream();
		try (ObjectOutputStream output = new ObjectOutputStream(saved)) {
			output.writeObject(play);
		}
		ReversiPlay restored;
		try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(saved.toByteArray()))) {
			restored = (ReversiPlay) input.readObject();
		}
		FakePresenter expected = new FakePresenter();
		FakePresenter actual = new FakePresenter();
		new ReversiInteractor(play, expected).redraw();
		new ReversiInteractor(restored, actual).redraw();
		assertEquals(expected.received(), actual.received());
	}

	/// @brief 開始した対局を返す
	/// @return 初期状態の対局
	private ReversiPlay startedGame() {
		ReversiPlay play = new ReversiPlay();
		new ReversiInteractor(play, new FakePresenter()).setSetting(setting());
		return play;
	}

	/// @brief 出来事から手順文字列を探す
	/// @param[in] events 出来事一覧
	/// @return 手順文字列
	private String moves(List<ReversiEvent> events) {
		return events.stream().filter(ReversiEvent.Moves.class::isInstance).map(ReversiEvent.Moves.class::cast)
			.findFirst().map(ReversiEvent.Moves::moves).orElseThrow();
	}
}
