package jp.gr.java_conf.yuta_yoshinaga.reversi.adapter;

import java.util.List;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiEvent;
import jp.gr.java_conf.yuta_yoshinaga.reversi.usecase.ReversiPresenter;
import net.arnx.jsonic.JSON;

/// @brief 対局出来事を JSON に変換
/// @class ReversiJsonPresenter
public class ReversiJsonPresenter implements ReversiPresenter {
	/// @brief 出来事を JSON で出力
	/// @param[in] events 出来事一覧
	/// @return 応答 JSON
	@Override public String output(List<ReversiEvent> events) {
		ResJson response = new ResJson();
		response.setAuth("[SUCCESS]");
		response.setCallbacks(new CallbacksJson());
		for (ReversiEvent event : events) {
			response.getCallbacks().getFuncs().add(toFunc(event));
		}
		return JSON.encode(response);
	}
	/// @brief 出来事を関数 JSON に変換
	/// @param[in] event 対局の出来事
	/// @return 関数 JSON
	private FuncsJson toFunc(ReversiEvent event) {
		return switch (event) {
		case ReversiEvent.ViewMsgDlg e -> func("ViewMsgDlg", e.title(), e.msg());
		case ReversiEvent.DrawSingle e -> func("DrawSingle", e.y(), e.x(), e.sts(), e.bk(), e.text());
		case ReversiEvent.CurColMsg e -> func("CurColMsg", e.text());
		case ReversiEvent.CurStsMsg e -> func("CurStsMsg", e.text());
		case ReversiEvent.Wait e -> func("Wait", e.time());
		case ReversiEvent.LastMove e -> func("LastMove", e.y(), e.x());
		case ReversiEvent.Moves e -> func("Moves", e.moves(), e.canUndo() ? "1" : "");
		case ReversiEvent.GameResult e -> func("GameResult", e.winner(), e.player(), e.level());
		};
	}
	/// @brief 関数 JSON を作成
	/// @param[in] name 関数名
	/// @param[in] params 引数一覧
	/// @return 関数 JSON
	private FuncsJson func(String name, Object... params) {
		FuncsJson result = new FuncsJson();
		result.setFunc(name);
		for (int i = 0; i < params.length; i++) {
			String value = String.valueOf(params[i]);
			switch (i) {
			case 0 -> result.setParam1(value);
			case 1 -> result.setParam2(value);
			case 2 -> result.setParam3(value);
			case 3 -> result.setParam4(value);
			case 4 -> result.setParam5(value);
			default -> throw new IllegalArgumentException("too many parameters");
			}
		}
		return result;
	}
	/// @brief 未知命令の JSON を出力
	/// @return 応答 JSON
	@Override public String outputUnknown() {
		ResJson response = new ResJson();
		response.setAuth("");
		return JSON.encode(response);
	}
}
