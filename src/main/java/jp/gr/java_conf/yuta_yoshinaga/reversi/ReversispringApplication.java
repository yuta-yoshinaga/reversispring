package jp.gr.java_conf.yuta_yoshinaga.reversi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.servlet.context.ServletComponentScan;

@SpringBootApplication
@ServletComponentScan
public class ReversispringApplication {

	public static void main(String[] args) {
		SpringApplication.run(ReversispringApplication.class, args);
	}

}
