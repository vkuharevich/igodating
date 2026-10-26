package com.igodating.user;

import com.igodating.commons.dto.ServiceEnum;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication()
public class UserApplication {

    static {
        ServiceEnum.setCurrentService(ServiceEnum.USER);
    }

    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
    }
}
