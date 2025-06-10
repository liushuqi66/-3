package com.gameagent;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 游戏攻略问答Agent系统 - 主应用类
 *
 * @author GameAgent Team
 * @version 1.0.0
 */
@SpringBootApplication
@EnableCaching
@EnableAsync
@EnableScheduling
public class GameAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(GameAgentApplication.class, args);
    }

    @Bean
    public CommandLineRunner startupMessage() {
        return args -> {
            System.out.println("\n========================================");
            System.out.println("  后端服务已启动: http://localhost:8080");
            System.out.println("  API 接口地址:   http://localhost:8080/api");
            System.out.println("  前端(开发模式): http://localhost:3000");
            System.out.println("========================================\n");
        };
    }
}
