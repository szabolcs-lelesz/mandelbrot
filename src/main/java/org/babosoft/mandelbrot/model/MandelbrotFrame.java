package org.babosoft.mandelbrot.model;

import lombok.Getter;
import org.springframework.stereotype.Component;

import javax.swing.*;

@Getter
@Component
public class MandelbrotFrame extends JFrame {
    private final MandelbrotPanel mandelbrotPanel;

    public MandelbrotFrame(MandelbrotPanel mandelbrotPanel) {
        this.mandelbrotPanel = mandelbrotPanel;
        setTitle("Spring Boot + Swing Mandelbrot");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.add(this.mandelbrotPanel);
        setSize(1024, 768);
        setLocationRelativeTo(null);
        setResizable(true);
    }
}
