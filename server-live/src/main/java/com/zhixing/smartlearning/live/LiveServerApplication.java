package com.zhixing.smartlearning.live;

import com.zhixing.smartlearning.live.config.JwtProperties;
import com.zhixing.smartlearning.live.config.ZegoProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@MapperScan("com.zhixing.smartlearning.live.mapper")
@EnableConfigurationProperties({JwtProperties.class, ZegoProperties.class})
public class LiveServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(LiveServerApplication.class, args);
    }
}
