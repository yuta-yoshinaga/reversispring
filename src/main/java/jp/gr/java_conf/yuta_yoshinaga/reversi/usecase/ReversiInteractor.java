package jp.gr.java_conf.yuta_yoshinaga.reversi.usecase;

import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;

/// @brief 対局操作を実行
/// @class ReversiInteractor
public class ReversiInteractor {
	private final ReversiPlay play;	//!< 対局
	private final ReversiPresenter presenter;	//!< 出力先

	/// @brief 対局操作を構成
	/// @param[in] play 対局
	/// @param[in] presenter 出力先
	public ReversiInteractor(ReversiPlay play, ReversiPresenter presenter) {
		this.play = play;
		this.presenter = presenter;
	}

	/// @brief 設定して新規対局
	/// @param[in] setting 対局設定
	/// @return 応答
	public String setSetting(ReversiSetting setting) {
		return run(() -> start(setting));
	}

	/// @brief 対局を続行または新規開始
	/// @param[in] setting 対局設定
	/// @return 応答
	public String resume(ReversiSetting setting) {
		return run(() -> {
			if (!play.continueGame(setting)) start(setting);
		});
	}

	/// @brief 対局を初期化
	/// @return 応答
	public String reset() {
		return run(play::reset);
	}

	/// @brief 盤面を再描画
	/// @return 応答
	public String redraw() {
		return run(play::redraw);
	}

	/// @brief 一手戻す
	/// @return 応答
	public String undo() {
		return run(play::undo);
	}

	/// @brief 指定位置に着手
	/// @param[in] y Y 座標
	/// @param[in] x X 座標
	/// @return 応答
	public String play(int y, int x) {
		return run(() -> play.play(y, x));
	}

	/// @brief 対局を新しく始める
	/// @param[in] setting 対局設定
	private void start(ReversiSetting setting) {
		play.setmSetting(setting);
		play.reset();
	}

	/// @brief 操作を実行して応答
	/// @param[in] action 対局操作
	/// @return 応答
	private String run(Runnable action) {
		play.takeEvents();
		action.run();
		return presenter.output(play.takeEvents());
	}
}
