package com.qiyebao.auction.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 中企文物拍卖平台 — Spring Boot 启动入口
 * <p>
 * 启动方式：{@code ./mvnw spring-boot:run -pl auction-admin -Dspring-boot.run.profiles=dev}
 */
@SpringBootApplication(scanBasePackages = "com.qiyebao.auction")
public class AuctionApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuctionApplication.class, args);
    }
}
