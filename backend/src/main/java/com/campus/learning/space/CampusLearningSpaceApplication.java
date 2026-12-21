package com.campus.learning.space;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 校园学习空间服务平台后端启动类。
 */
@SpringBootApplication
@EnableScheduling
public class CampusLearningSpaceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampusLearningSpaceApplication.class, args);
    }
}
