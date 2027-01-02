package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.Reversi;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiConst;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiCpu;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPoint;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;

/// @brief CPU の着手選択試験
/// @class ReversiCpuTest
class ReversiCpuTest {
	/// @brief nextInt の上限を記録する乱数
	private static class BoundRandom extends Random {
		private final List<Integer> bounds = new ArrayList<>();	//!< 記録した上限
		/// @brief 乱数上限を記録して 0 を返す
		/// @param[in] bound 上限
		/// @return 固定値 0
		@Override public int nextInt(int bound) {
			bounds.add(bound);
			return 0;
		}
		/// @brief 記録した上限を返す
		/// @return 上限一覧
		private List<Integer> bounds() { return List.copyOf(bounds); }
	}
	/// @brief 初期盤の各強さで選択手と乱数を確認
	@Test void choosesOpeningMovesAtBothBoardSizes() {
		for (int size : new int[] { 6, 8 }) {
			for (int type : new int[] { ReversiConst.DEF_TYPE_EASY, ReversiConst.DEF_TYPE_NOR, ReversiConst.DEF_TYPE_FAIR, ReversiConst.DEF_TYPE_HARD }) {
				ReversiSetting setting = setting(size, type);
				Reversi board = new Reversi(size, size);
				board.reset();
				int count = board.getPointCnt(ReversiConst.REVERSI_STS_BLACK);
				BoundRandom random = new BoundRandom();
				ReversiPoint point = new ReversiCpu().choose(board, setting, ReversiConst.REVERSI_STS_BLACK, 1, random);
				assertNotNull(point);
				assertTrue(board.getMasuStsEna(ReversiConst.REVERSI_STS_BLACK, point.getY(), point.getX()) != 0);
				assertEquals(count, random.bounds().getFirst());
				if (type == ReversiConst.DEF_TYPE_EASY) {
					assertEquals(List.of(count), random.bounds());
					ReversiPoint expected = board.getPoint(ReversiConst.REVERSI_STS_BLACK, 0);
					assertEquals(expected.getY(), point.getY());
					assertEquals(expected.getX(), point.getX());
				} else if (type == ReversiConst.DEF_TYPE_FAIR || type == ReversiConst.DEF_TYPE_HARD) {
					assertEquals(2, random.bounds().size());
					assertTrue(random.bounds().get(1) <= count);
				} else {
					assertEquals(List.of(count), random.bounds());
				}
				BoundRandom repeatRandom = new BoundRandom();
				ReversiPoint repeat = new ReversiCpu().choose(board, setting, ReversiConst.REVERSI_STS_BLACK, 1, repeatRandom);
				assertEquals(point.getY(), repeat.getY());
				assertEquals(point.getX(), repeat.getX());
				assertEquals(random.bounds(), repeatRandom.bounds());
			}
		}
	}
	/// @brief 普通の強さは、角に置けるなら角に置く
	@Test void normalTakesTheCorner() {
		Reversi board = new Reversi(8, 8);
		board.reset();
		board.setMasuStsForcibly(ReversiConst.REVERSI_STS_BLACK, 0, 2);
		board.setMasuStsForcibly(ReversiConst.REVERSI_STS_WHITE, 0, 1);
		ReversiPoint white = board.getPoint(ReversiConst.REVERSI_STS_WHITE, 0);
		assertEquals(0, board.setMasuSts(ReversiConst.REVERSI_STS_WHITE, white.getY(), white.getX()));
		assertTrue(board.getPointCnt(ReversiConst.REVERSI_STS_BLACK) > 1);
		for (int drawn = 0; drawn < board.getPointCnt(ReversiConst.REVERSI_STS_BLACK); drawn++) {
			int value = drawn;
			ReversiPoint point = new ReversiCpu().choose(board, setting(8, ReversiConst.DEF_TYPE_NOR), ReversiConst.REVERSI_STS_BLACK, 1, new Random() {
				@Override public int nextInt(int bound) { return Math.min(value, bound - 1); }
			});
			assertEquals(0, point.getY());
			assertEquals(0, point.getX());
		}
	}
	/// @brief 指定盤面設定を作る
	/// @param[in] size 盤面サイズ
	/// @param[in] type CPU の強さ
	/// @return 対局設定
	private ReversiSetting setting(int size, int type) {
		ReversiSetting setting = new ReversiSetting();
		setting.setmType(type);
		setting.setmMasuCnt(size);
		return setting;
	}
}
