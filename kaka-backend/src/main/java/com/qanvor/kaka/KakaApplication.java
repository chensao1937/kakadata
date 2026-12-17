package com.qanvor.kaka;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.qanvor.kaka.modules.**.mapper")
public class KakaApplication {

    public static void main(String[] args) {
        SpringApplication.run(KakaApplication.class, args);
    }
}
