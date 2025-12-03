package org.babosoft.mandelbrot;

import org.babosoft.mandelbrot.model.MandelbrotFrame;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;

import javax.swing.*;

@SpringBootApplication
public class MandelbrotApplication {

    public static void main(String[] args) {
        new SpringApplicationBuilder(MandelbrotApplication.class)
                .headless(false) // FONTOS: Engedélyezzük a GUI-t (képernyőt)
                .run(args);
    }
    @Bean
    public CommandLineRunner run(MandelbrotFrame frame) {
        return args -> {
            // A Swing UI-t mindig az EDT szálon kell kezelni
            SwingUtilities.invokeLater(() -> {
                frame.setVisible(true);
            });
        };
    }

}
