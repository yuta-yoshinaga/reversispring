package jp.gr.java_conf.yuta_yoshinaga.reversi.model;


/// @brief 対局中に発生する出来事
/// @class ReversiEvent
public sealed interface ReversiEvent {
	/// @brief メッセージ表示
	/// @param[in] title タイトル
	/// @param[in] msg 本文
	record ViewMsgDlg(String title, String msg) implements ReversiEvent {}
	/// @brief マス描画
	/// @param[in] y Y 座標
	/// @param[in] x X 座標
	/// @param[in] sts 状態
	/// @param[in] bk 背景
	/// @param[in] text 表示文字
	record DrawSingle(int y, int x, int sts, int bk, String text) implements ReversiEvent {}
	/// @brief 現在色表示
	/// @param[in] text 表示文字
	record CurColMsg(String text) implements ReversiEvent {}
	/// @brief 現在状態表示
	/// @param[in] text 表示文字
	record CurStsMsg(String text) implements ReversiEvent {}
	/// @brief 待機
	/// @param[in] time 時間
	record Wait(int time) implements ReversiEvent {}
	/// @brief 最終着手
	/// @param[in] y Y 座標
	/// @param[in] x X 座標
	record LastMove(int y, int x) implements ReversiEvent {}
	/// @brief 着手一覧
	/// @param[in] moves 着手一覧
	/// @param[in] canUndo 待った可能フラグ
	record Moves(String moves, boolean canUndo) implements ReversiEvent {}
	/// @brief 対局結果
	/// @param[in] winner 勝者
	/// @param[in] player プレイヤー色
	/// @param[in] level CPU 強さ
	record GameResult(int winner, int player, int level) implements ReversiEvent {}
}
