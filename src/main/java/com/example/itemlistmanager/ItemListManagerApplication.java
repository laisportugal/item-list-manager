package com.example.itemlistmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public final class ItemListManagerApplication {

    private ItemListManagerApplication() { }

    public static void main(final String[] args) {
        SpringApplication.run(ItemListManagerApplication.class, args);
    }

}
