package com.aed.sortie;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.aed.sortie.mapper")
@SpringBootApplication
public class SortieServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SortieServiceApplication.class, args);
    }
}
