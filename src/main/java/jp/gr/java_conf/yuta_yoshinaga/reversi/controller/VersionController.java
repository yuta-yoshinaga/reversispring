package jp.gr.java_conf.yuta_yoshinaga.reversi.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Reports the source revision included in the running image. */
@RestController
public class VersionController {
	private final String commit;			//!< The revision from the environment, or empty

	/**
	 * Takes the revision that Render sets when the server starts.
	 * @param commit revision, or empty when unset
	 */
	public VersionController(@Value("${RENDER_GIT_COMMIT:}") String commit) {
		this.commit = commit;
	}

	/**
	 * Returns the revision without creating a session.
	 * @return the revision, or unknown, as plain text
	 */
	@GetMapping(value = "/version", produces = MediaType.TEXT_PLAIN_VALUE)
	public ResponseEntity<String> version() {
		String value = commit == null || commit.isEmpty() ? "unknown" : commit;
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
				.cacheControl(CacheControl.noStore())
				.body(value + "\n");
	}
}
