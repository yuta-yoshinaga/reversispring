package jp.gr.java_conf.yuta_yoshinaga.reversi.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import jp.gr.java_conf.yuta_yoshinaga.reversi.controller.VersionController;

class VersionControllerTest {
	@Test
	void returnsCommitWithNewline() {
		var response = new VersionController("0123456789abcdef").version();

		assertEquals(200, response.getStatusCode().value());
		assertEquals("0123456789abcdef\n", response.getBody());
		assertEquals(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8), response.getHeaders().getContentType());
		assertEquals("no-store", response.getHeaders().getCacheControl());
	}

	@Test
	void returnsUnknownWhenCommitIsMissingOrEmpty() {
		for (String commit : new String[] { null, "" }) {
			var response = new VersionController(commit).version();
			assertEquals("unknown\n", response.getBody());
			assertEquals(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8), response.getHeaders().getContentType());
			assertEquals("no-store", response.getHeaders().getCacheControl());
		}
	}
}
