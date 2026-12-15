package com.animeartshop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync // emails are sent in the background so checkout stays fast
public class AnimeArtShopApplication {
    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true"); // image processing without a screen
        SpringApplication.run(AnimeArtShopApplication.class, args);
    }
}
