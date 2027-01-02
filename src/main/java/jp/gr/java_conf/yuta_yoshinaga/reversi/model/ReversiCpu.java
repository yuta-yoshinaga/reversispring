package jp.gr.java_conf.yuta_yoshinaga.reversi.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/// @brief CPU の着手を選択
/// @class ReversiCpu
public final class ReversiCpu {
	/// @brief 指定条件で手を選ぶ
	/// @param[in] board 盤面
	/// @param[in] setting 対局設定
	/// @param[in] color CPU 色
	/// @param[in] budget 探索予算
	/// @param[in] random 乱数
	/// @return 選んだ手
	public ReversiPoint choose(Reversi board, ReversiSetting setting, int color, int budget, Random random) {
		int pointCount = board.getPointCnt(color);
		ReversiPoint initial = board.getPoint(color, random.nextInt(pointCount));
		if (initial == null) {
			return null;
		}
		if (setting.getmType() == ReversiConst.DEF_TYPE_HARD || setting.getmType() == ReversiConst.DEF_TYPE_FAIR) {
			return chooseBySearch(board, setting, color, budget, random, pointCount);
		}
		if (setting.getmType() == ReversiConst.DEF_TYPE_NOR) {
			return chooseNormal(board, setting, color, initial, random);
		}
		return initial;
	}

	/// @brief 探索で手を選ぶ
	/// @param[in] board 盤面
	/// @param[in] setting 対局設定
	/// @param[in] color CPU 色
	/// @param[in] budget 探索予算
	/// @param[in] random 乱数
	/// @param[in] pointCount 打てる手の数
	/// @return 選んだ手
	private ReversiPoint chooseBySearch(Reversi board, ReversiSetting setting, int color, int budget, Random random, int pointCount) {
		int size = setting.getmMasuCnt();
		int[] cells = new int[size * size];
		int[] moves = new int[pointCount];
		for (int row = 0; row < size; row++) {
			for (int col = 0; col < size; col++) {
				cells[row * size + col] = board.getMasuSts(row, col);
			}
		}
		for (int i = 0; i < pointCount; i++) {
			ReversiPoint point = board.getPoint(color, i);
			moves[i] = point.getY() * size + point.getX();
		}
		int[] best = new ReversiSearch(cells, size, ReversiSearch.levelBudget(setting.getmType(), size, budget)).best(moves, color);
		int selected = best[random.nextInt(best.length)];
		return point(selected / size, selected % size);
	}

	/// @brief 普通の強さの手を選ぶ
	/// @param[in] board 盤面
	/// @param[in] setting 対局設定
	/// @param[in] color CPU 色
	/// @param[in] initial 最初に乱数で選んだ手
	/// @param[in] random 乱数
	/// @return 選んだ手
	private ReversiPoint chooseNormal(Reversi board, ReversiSetting setting, int color, ReversiPoint initial, Random random) {
		int size = setting.getmMasuCnt();
		int other = color == ReversiConst.REVERSI_STS_BLACK ? ReversiConst.REVERSI_STS_WHITE : ReversiConst.REVERSI_STS_BLACK;
		int otherCount = board.getBetCnt(other);
		List<ReversiPoint> normal = new ArrayList<>();
		List<ReversiPoint> risky = new ArrayList<>();	// 角の一つ手前。相手に角を取られやすい
		ReversiPoint perfect = null;
		int priority = 0;
		int selected = 0;
		for (int row = 0; row < size; row++) {
			for (int col = 0; col < size; col++) {
				if (board.getMasuStsEna(color, row, col) == 0) continue;
				(board.getEdgeSideOne(row, col) == 0 ? risky : normal).add(point(row, col));
				int found = priority(board, row, col);
				if (found != 0 && found >= priority) {
					priority = found;
					selected = normal.size() - 1;
				}
				// *** パーフェクトゲームなら *** //
				if (board.getMasuStsCnt(color, row, col) == otherCount) perfect = point(row, col);
			}
		}
		if (perfect != null) return perfect;
		List<ReversiPoint> candidates = normal.isEmpty() ? risky : normal;
		if (candidates.isEmpty()) return initial;
		// 優先する手があっても乱数は引く。引く回数が変わると、記録した対局と合わなくなる
		int usual = usualIndex(board, color, candidates, random);
		if (priority == 0) selected = normal.isEmpty() ? safeIndex(board, color, risky, usual) : usual;
		return candidates.get(selected);
	}

	/// @brief 優先してとらせる度合い
	/// @param[in] board 盤面
	/// @param[in] row Y 座標
	/// @param[in] col X 座標
	/// @return 角は 3、角の二つ手前は 2、角の三つ手前は 1、ほかは 0
	private int priority(Reversi board, int row, int col) {
		if (board.getEdgeSideZero(row, col) == 0) return 3;
		if (board.getEdgeSideTwo(row, col) == 0) return 2;
		if (board.getEdgeSideThree(row, col) == 0) return 1;
		return 0;
	}

	/// @brief 優先する手がないときの選び方
	/// @param[in] board 盤面
	/// @param[in] color CPU 色
	/// @param[in] candidates 候補
	/// @param[in] random 乱数
	/// @return 状態が 2 の最後の候補の番号。なければ乱数で選んだ番号
	private int usualIndex(Reversi board, int color, List<ReversiPoint> candidates, Random random) {
		for (int i = candidates.size() - 1; i >= 0; i--) {
			if (board.getMasuStsEna(color, candidates.get(i).getY(), candidates.get(i).getX()) == 2) return i;
		}
		return random.nextInt(candidates.size());
	}

	/// @brief 角の一つ手前から、角を取られない手を選ぶ
	/// @param[in] board 盤面
	/// @param[in] color CPU 色
	/// @param[in] risky 角の一つ手前の候補
	/// @param[in] usual 取られない手がないときの番号
	/// @return 選んだ番号
	private int safeIndex(Reversi board, int color, List<ReversiPoint> risky, int usual) {
		for (int i = risky.size() - 1; i >= 0; i--) {
			if (board.checkEdge(color, risky.get(i).getY(), risky.get(i).getX()) != 0) return i;
		}
		return usual;
	}

	/// @brief 座標から手を作る
	/// @param[in] y Y 座標
	/// @param[in] x X 座標
	/// @return 手
	private ReversiPoint point(int y, int x) {
		ReversiPoint result = new ReversiPoint();
		result.setY(y);
		result.setX(x);
		return result;
	}
}
