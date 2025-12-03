package org.babosoft.mandelbrot.model;

import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveAction;

@Component
public class MandelbrotPanel extends JPanel {
    private static final int MAX_ITERATIONS = 2000;
    private final double ZOOM_FACTOR = 2.0;
    private final ForkJoinPool pool = new ForkJoinPool();
    private double zoom = 200.0;
    private double panX, panY;
    private BufferedImage image;
    private int[] pixels;
    private boolean isRendering = false;

    public MandelbrotPanel() {
        setPreferredSize(new Dimension(800, 600));
        setBackground(Color.BLACK);
        setFocusable(true);

        panX = 400 - (400 / 1.0);
        panY = 300;

        // --- Egér kezelés ---
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isRendering) return;

                double clickX = (e.getX() - panX) / zoom;
                double clickY = (e.getY() - panY) / zoom;

                if (SwingUtilities.isLeftMouseButton(e)) {
                    zoom *= ZOOM_FACTOR;
                } else if (SwingUtilities.isRightMouseButton(e)) {
                    zoom /= ZOOM_FACTOR;
                }

                panX = (getWidth() / 2.0) - (clickX * zoom);
                panY = (getHeight() / 2.0) - (clickY * zoom);

                render();
            }
        });

        // --- Billentyű kezelés ---
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_R) resetView();
                else if (e.getKeyCode() == KeyEvent.VK_S) saveImage();
            }
        });

        // --- Átméretezés ---
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                initImage();
                if (zoom == 200.0) resetView();
                else render();
            }
        });
    }

    private void initImage() {
        if (getWidth() <= 0 || getHeight() <= 0) return;
        image = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_RGB);
        pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private void resetView() {
        zoom = 200.0;
        panX = (getWidth() / 2.0) - ((-0.5) * zoom);
        panY = getHeight() / 2.0;
        render();
    }

    // --- A RENDERELÉS (RecursiveAction-nel) ---
    private void render() {
        if (image == null) return;
        isRendering = true;
        repaint();

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                int width = getWidth();
                int height = getHeight();

                // Létrehozzuk a "Gyökér" feladatot, ami a teljes képet lefedi (0-tól height-ig)
                MandelbrotTask rootTask = new MandelbrotTask(
                        pixels, width, 0, height,
                        zoom, panX, panY
                );

                // Elindítjuk a Pool-ban és megvárjuk, amíg végez
                pool.invoke(rootTask);

                return null;
            }

            @Override
            protected void done() {
                isRendering = false;
                repaint();
            }
        }.execute();
    }

    //  (thread safety)
    static class MandelbrotTask extends RecursiveAction {
        private static final int THRESHOLD = 50; // Ha ennyi sor maradt, akkor számolunk, nem darabolunk tovább

        private final int[] pixels;
        private final int width;
        private final int startY, endY; // Mettől meddig (sorok)
        private final double zoom, panX, panY;

        public MandelbrotTask(int[] pixels, int width, int startY, int endY, double zoom, double panX, double panY) {
            this.pixels = pixels;
            this.width = width;
            this.startY = startY;
            this.endY = endY;
            this.zoom = zoom;
            this.panX = panX;
            this.panY = panY;
        }

        @Override
        protected void compute() {
            int rows = endY - startY;

            // rekurzió kilépési feltétel
            if (rows <= THRESHOLD) {
                computeDirectly();
            }
            //
            else {
                int mid = startY + rows / 2;
                // Két új feladat létrehozása és párhuzamos indítása
                invokeAll(
                        new MandelbrotTask(pixels, width, startY, mid, zoom, panX, panY),
                        new MandelbrotTask(pixels, width, mid, endY, zoom, panX, panY)
                );
            }
        }

        private void computeDirectly() {
            for (int y = startY; y < endY; y++) {
                for (int x = 0; x < width; x++) {
                    double cX = (x - panX) / zoom;
                    double cY = (y - panY) / zoom;
                    double zx = 0, zy = 0;
                    double zx2 = 0, zy2 = 0;
                    int iter = 0;

                    while (zx2 + zy2 < 4 && iter < MAX_ITERATIONS) {
                        zy = 2 * zx * zy + cY;
                        zx = zx2 - zy2 + cX;
                        zx2 = zx * zx;
                        zy2 = zy * zy;
                        iter++;
                    }

                    // Színezés és írás a tömbbe
                    int color;
                    if (iter == MAX_ITERATIONS) {
                        color = 0;
                    } else {
                        float hue = 0.7f + (float) iter / 200f;
                        color = Color.HSBtoRGB(hue, 0.8f, 1.0f);
                    }

                    pixels[y * width + x] = color;
                }
            }
        }
    }

    // --- Megjelenítés és Mentés ---
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (image != null) {
            g.drawImage(image, 0, 0, null);
        }

        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        if (isRendering) {
            g.setColor(Color.RED);
            g.drawString("SZÁMÍTÁS FOLYAMATBAN...", 20, 30);
        } else {
            g.drawString(String.format("Zoom: %.1f", zoom), 20, 30);
            g.drawString("Bal/Jobb klikk: Zoom +/- | 'R': Reset | 'S': Mentés", 20, 50);
        }
    }

    private void saveImage() {
        if (isRendering) return;
        try {
            String filename = "mandelbrot_" + System.currentTimeMillis() + ".png";
            ImageIO.write(image, "png", new File(filename));
            JOptionPane.showMessageDialog(this, "Kép elmentve: " + filename);
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }
}