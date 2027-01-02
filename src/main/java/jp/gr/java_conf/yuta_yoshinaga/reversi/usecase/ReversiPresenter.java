package jp.gr.java_conf.yuta_yoshinaga.reversi.usecase;


import java.util.List;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiEvent;

/// @brief 対局結果の出力
/// @class ReversiPresenter
public interface ReversiPresenter {
	/// @brief 出来事を出力
	/// @param[in] events 出来事一覧
	/// @return 応答文字列
	String output(List<ReversiEvent> events);
	/// @brief 未知の命令を出力
	/// @return 応答文字列
	String outputUnknown();
}
