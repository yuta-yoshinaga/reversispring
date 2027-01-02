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

import java.util.Random;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import jp.gr.java_conf.yuta_yoshinaga.reversi.adapter.ReversiJsonPresenter;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiPlay;
import jp.gr.java_conf.yuta_yoshinaga.reversi.model.ReversiSetting;
import jp.gr.java_conf.yuta_yoshinaga.reversi.usecase.ReversiInteractor;
import jp.gr.java_conf.yuta_yoshinaga.reversi.usecase.ReversiPresenter;
import net.arnx.jsonic.JSON;

////////////////////////////////////////////////////////////////////////////////
///	@class		ReversiController
///	@brief		リバーシコントローラークラス
////////////////////////////////////////////////////////////////////////////////
@RestController
public class ReversiController {
	private final Random random;	//!< すべての対局で使う乱数

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			コンストラクタ
	////////////////////////////////////////////////////////////////////////////////
	@Autowired
	public ReversiController() {
		this(new Random());
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			乱数を指定するコンストラクタ。試験で決まった数列を使う
	///	@param[in]	random 乱数
	////////////////////////////////////////////////////////////////////////////////
	public ReversiController(Random random) {
		this.random = random;
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			フロントコントローラー
	///	@param[in]	request HTTPリクエスト
	///	@param[in,out]	servletResponse HTTPレスポンス。対局の cookie を入れる
	///	@return			JSON 応答
	////////////////////////////////////////////////////////////////////////////////
	@PostMapping("/FrontController")
	public ResponseEntity<String> frontController(HttpServletRequest request, HttpServletResponse servletResponse) {
		ReversiPresenter presenter = new ReversiJsonPresenter();
		String func = request.getParameter("func");
		HttpSession session = request.getSession(false);
		ReversiPlay rvPlay = session == null ? null : (ReversiPlay) session.getAttribute("rvPlay");
		if (rvPlay == null) rvPlay = GameCookie.read(request);

		ReversiSetting setting = null;
		if ("setSetting".equals(func) || "resume".equals(func)) {
			setting = decodeSetting(request.getParameter("para"));
			if (setting == null || !setting.checkValues()) return json(HttpStatus.BAD_REQUEST, presenter.outputUnknown());
			if (rvPlay == null) rvPlay = new ReversiPlay();
		} else if (!"redraw".equals(func) && !"undo".equals(func) && !"reset".equals(func) && !"reversiPlay".equals(func)) {
			return json(HttpStatus.OK, presenter.outputUnknown());
		} else if (rvPlay == null) {
			return json(HttpStatus.CONFLICT, presenter.outputUnknown());
		}
		// 2 つのタブが同じ対局に同時に命令を送ると対局が壊れるため、1 つずつ処理する
		synchronized (rvPlay) {
			rvPlay.setR(this.random);
			ReversiInteractor interactor = new ReversiInteractor(rvPlay, presenter);
			String reply = switch (func) {
				case "redraw" -> interactor.redraw();
				case "undo" -> interactor.undo();
				case "reset" -> interactor.reset();
				case "reversiPlay" -> interactor.play(parseCoordinate(request.getParameter("y")), parseCoordinate(request.getParameter("x")));
				case "resume" -> interactor.resume(setting);
				default -> interactor.setSetting(setting);
			};
			request.getSession(true).setAttribute("rvPlay", rvPlay);
			GameCookie.write(request, servletResponse, rvPlay);
			return json(HttpStatus.OK, reply);
		}
	}

	////////////////////////////////////////////////////////////////////////////////
	///	@brief			JSON の応答を作る
	///	@param[in]	status HTTP ステータス
	///	@param[in]	body JSON
	///	@return			JSON 応答
	////////////////////////////////////////////////////////////////////////////////
	private static ResponseEntity<String> json(HttpStatus status, String body) {
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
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
}
