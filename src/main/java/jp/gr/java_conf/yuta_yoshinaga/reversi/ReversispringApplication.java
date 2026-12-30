package jp.gr.java_conf.yuta_yoshinaga.reversi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.servlet.context.ServletComponentScan;

////////////////////////////////////////////////////////////////////////////////
/// @brief アプリケーションの起動クラス
////////////////////////////////////////////////////////////////////////////////
@SpringBootApplication
@ServletComponentScan
public class ReversispringApplication {

	////////////////////////////////////////////////////////////////////////////////
	/// @brief アプリケーションを起動する
	/// @param[in] args コマンドライン引数
	public static void main(String[] args) {
		SpringApplication.run(ReversispringApplication.class, args);
	}

}
