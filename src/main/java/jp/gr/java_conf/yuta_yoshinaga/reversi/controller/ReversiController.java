////////////////////////////////////////////////////////////////////////////////
///	@file			ReversiController.java
///	@brief			リバーシコントローラークラス実装ファイル
///	@author			Yuta Yoshinaga
///	@date			2020.02.22
///	$Version:		$
///	$Revision:		$
///
/// (c) 2020 Yuta Yoshinaga.
///
/// Released under the MIT License. See the LICENSE file for details.
///
////////////////////////////////////////////////////////////////////////////////

package jp.gr.java_conf.yuta_yoshinaga.reversi.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.gr.java_conf.yuta_yoshinaga.reversi.model.CallbacksJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.FuncsJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ResJson;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayDelegate;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlayInterface;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;
import jp.gr.java_conf.yuta_yoshinaga.reversi.service.ReversiService;
import net.arnx.jsonic.JSON;

////////////////////////////////////////////////////////////////////////////////
///	@class		ReversiController
///	@brief		リバーシコントローラークラス
////////////////////////////////////////////////////////////////////////////////
@RestController
public class ReversiController implements ReversiPlayInterface {
	@Autowired
	ReversiService service;	//!< リバーシサービスクラス

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			フロントコントローラー
	///	@param[in]	request HTTPリクエスト
	///	@param[in,out]	servletResponse HTTPレスポンス。対局の cookie を入れる
	///	@return			JSON 応答
	////////////////////////////////////////////////////////////////////////////////
	@PostMapping("/FrontController")
	public ResponseEntity<ResJson> frontController(HttpServletRequest request, HttpServletResponse servletResponse) {
		ResJson response = new ResJson();
		response.setAuth("");
		response.setCallbacks(new CallbacksJson());
		String func = request.getParameter("func");
		HttpSession session = request.getSession(false);
		ReversiPlay rvPlay = session == null ? null : (ReversiPlay) session.getAttribute("rvPlay");
		if (rvPlay == null) {
			rvPlay = GameCookie.read(request);
			if (rvPlay != null) rvPlay.setmDelegate(new ReversiPlayDelegate(this));
		}

		if ("setSetting".equals(func) || "resume".equals(func)) {
			ReversiSetting setting = decodeSetting(request.getParameter("para"));
			if (setting == null || !setting.checkValues()) return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
			boolean resume = "resume".equals(func) && rvPlay != null;
			if (rvPlay == null) {
				rvPlay = new ReversiPlay();
				rvPlay.setmDelegate(new ReversiPlayDelegate(this));
			}
			rvPlay.setmCallbacks(new CallbacksJson());
			service.startOrResume(rvPlay, setting, resume);
		} else if ("redraw".equals(func) || "undo".equals(func) || "reset".equals(func) || "reversiPlay".equals(func)) {
			if (rvPlay == null) return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
			rvPlay.setmCallbacks(new CallbacksJson());
			switch (func) {
				case "redraw" -> service.redraw(rvPlay);
				case "undo" -> service.undo(rvPlay);
				case "reset" -> service.reset(rvPlay);
				case "reversiPlay" -> service.play(rvPlay, parseCoordinate(request.getParameter("y")), parseCoordinate(request.getParameter("x")));
				default -> throw new IllegalStateException("Unknown command");
			}
		} else {
			return ResponseEntity.ok(response);
		}
		request.getSession(true).setAttribute("rvPlay", rvPlay);
		GameCookie.write(request, servletResponse, rvPlay);
		response.setAuth("[SUCCESS]");
		response.setCallbacks(rvPlay.getmCallbacks());
		return ResponseEntity.ok(response);
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			設定文字列を解析
	///	@param[in]	para 設定JSON
	///	@return			設定。解析できない場合は null
	////////////////////////////////////////////////////////////////////////////////
	private ReversiSetting decodeSetting(String para) {
		if (para == null || para.trim().isEmpty()) return null;
		try {
			return JSON.decode(para, ReversiSetting.class);
		} catch (RuntimeException exception) {
			return null;
		}
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			座標パラメータを整数に変換
	///	@param[in]	value 座標文字列
	///	@return			整数に変換できない場合は -1
	////////////////////////////////////////////////////////////////////////////////
	private int parseCoordinate(String value) {
		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException exception) {
			return -1;
		}
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			メッセージダイアログ
	///	@param[in]	title タイトル
	///	@param[in]	msg メッセージ
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson ViewMsgDlg(String title, String msg) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("ViewMsgDlg");
		funcs.setParam1(title);
		funcs.setParam2(msg);
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			1マス描画
	///	@param[in]	y Y座標
	///	@param[in]	x X座標
	///	@param[in]	sts ステータス
	///	@param[in]	bk 背景
	///	@param[in]	text テキスト
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson DrawSingle(int y, int x, int sts, int bk, String text) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("DrawSingle");
		funcs.setParam1(String.valueOf(y));
		funcs.setParam2(String.valueOf(x));
		funcs.setParam3(String.valueOf(sts));
		funcs.setParam4(String.valueOf(bk));
		funcs.setParam5(text);
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			現在の色メッセージ
	///	@param[in]	text テキスト
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson CurColMsg(String text) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("CurColMsg");
		funcs.setParam1(text);
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			現在のステータスメッセージ
	///	@param[in]	text テキスト
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson CurStsMsg(String text) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("CurStsMsg");
		funcs.setParam1(text);
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			ウェイト
	///	@param[in]	time ウェイト時間(msec)
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson Wait(int time) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("Wait");
		funcs.setParam1(String.valueOf(time));
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			最後の着手位置
	///	@param[in]	y Y座標
	///	@param[in]	x X座標
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson LastMove(int y, int x) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("LastMove");
		funcs.setParam1(String.valueOf(y));
		funcs.setParam2(String.valueOf(x));
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			着手の一覧
	///	@param[in]	moves 着手の一覧
	///	@param[in]	canUndo 待ったができるか
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson Moves(String moves, boolean canUndo) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("Moves");
		funcs.setParam1(moves);
		funcs.setParam2(canUndo ? "1" : "");
		return funcs;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			対局結果
	///	@param[in]	winner 勝者の色。引き分けは 0
	///	@param[in]	player プレイヤーの色
	///	@param[in]	level CPU の強さ
	///	@return			FuncsJson
	////////////////////////////////////////////////////////////////////////////////
	@Override
	public FuncsJson GameResult(int winner, int player, int level) {
		FuncsJson funcs = new FuncsJson();
		funcs.setFunc("GameResult");
		funcs.setParam1(String.valueOf(winner));
		funcs.setParam2(String.valueOf(player));
		funcs.setParam3(String.valueOf(level));
		return funcs;
	}

}
