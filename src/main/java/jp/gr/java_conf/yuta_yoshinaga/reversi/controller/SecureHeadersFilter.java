package jp.gr.java_conf.yuta_yoshinaga.reversi.controller;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

////////////////////////////////////////////////////////////////////////////////
/// @brief セキュリティ関連ヘッダーを設定するフィルター
////////////////////////////////////////////////////////////////////////////////
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecureHeadersFilter implements Filter {
	////////////////////////////////////////////////////////////////////////////////
	/// @brief レスポンスにセキュリティ関連ヘッダーを設定する
	/// @param[in] request サーブレットリクエスト
	/// @param[in] response サーブレットレスポンス
	/// @param[in] chain 次のフィルター処理
	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
			throws IOException, ServletException {
		// CrossSiteFilter may stop the chain with 403, so run this filter first.
		HttpServletResponse httpResponse = (HttpServletResponse) response;
		httpResponse.setHeader("X-Content-Type-Options", "nosniff");
		httpResponse.setHeader("Referrer-Policy", "same-origin");
		chain.doFilter(request, response);
	}
}
