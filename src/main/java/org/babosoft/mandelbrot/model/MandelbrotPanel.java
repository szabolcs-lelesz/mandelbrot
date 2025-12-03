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
import java.util.stream.IntStream;

@Component
public class MandelbrotPanel extends JPanel {
    private final int MAX_ITERATIONS = 2000; // Nagyobb részletesség
    private final double ZOOM_FACTOR = 2.0;

    // --- Állapotváltozók ---
    private double zoom = 200.0;
    private double panX, panY;
    private BufferedImage image;
    private int[] pixels; // Közvetlen hozzáférés a képpontokhoz a gyorsasághoz
    private boolean isRendering = false; // Hogy ne indítsunk rá új számítást, ha még fut

    public MandelbrotPanel() {
        // Kezdeti beállítások: ablak közepére igazítás
        setPreferredSize(new Dimension(800, 600));
        setBackground(Color.BLACK);
        setFocusable(true); // Kell a billentyűparancsokhoz

        // Alapértelmezett pozíció beállítása az ablakméret ismeretében később történik
        // De inicializálhatunk egy "biztos" kezdőértéket
        panX = 400 - (400 / 1.0); // Dummy érték, resize-nál pontosítjuk
        panY = 300;

        // --- Egér kezelés (Zoom) ---
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isRendering) return; // Ne zavarjuk a folyamatban lévő rajzolást

                double clickX = (e.getX() - panX) / zoom;
                double clickY = (e.getY() - panY) / zoom;

                if (SwingUtilities.isLeftMouseButton(e)) {
                    zoom *= ZOOM_FACTOR;
                } else if (SwingUtilities.isRightMouseButton(e)) {
                    zoom /= ZOOM_FACTOR;
                }

                // Újraközepítés a kattintás helyére
                panX = (getWidth() / 2.0) - (clickX * zoom);
                panY = (getHeight() / 2.0) - (clickY * zoom);

                render();
            }
        });

        // --- Billentyű kezelés (Mentés, Reset) ---
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_R) {
                    resetView();
                } else if (e.getKeyCode() == KeyEvent.VK_S) {
                    saveImage();
                }
            }
        });

        // Ablak átméretezés figyelése
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                initImage(); // Újrapufferezés, ha változik az ablakméret
                if (zoom == 200.0) resetView(); // Ha alapállapotban vagyunk, igazodjunk
                else render();
            }
        });
    }

    private void initImage() {
        if (getWidth() <= 0 || getHeight() <= 0) return;

        // Puffer létrehozása
        image = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_RGB);
        // Itt a trükk: elkérjük a belső int[] tömböt a gyors íráshoz
        pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private void resetView() {
        zoom = 200.0;
        panX = (getWidth() / 2.0) - ((-0.5) * zoom); // A Mandelbrot közepe kb -0.5
        panY = getHeight() / 2.0;
        render();
    }

    // --- A Renderelés (Háttérszálon) ---
    private void render() {
        if (image == null) return;
        isRendering = true;
        repaint(); // Hogy megjelenjen a "Renderelés..." felirat

        // SwingWorker használata, hogy ne fagyjon le az ablak
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                int width = getWidth();
                int height = getHeight();

                // Párhuzamos számítás
                IntStream.range(0, height).parallel().forEach(y -> {
                    for (int x = 0; x < width; x++) {
                        // Mandelbrot matek
                        double cX = (x - panX) / zoom;
                        double cY = (y - panY) / zoom;
                        double zx = 0, zy = 0;
                        int iter = 0;

                        // Optimalizált ciklus: zx^2 + zy^2 kiszámítása csak egyszer per iter
                        double zx2 = 0, zy2 = 0;
                        while (zx2 + zy2 < 4 && iter < MAX_ITERATIONS) {
                            zy = 2 * zx * zy + cY;
                            zx = zx2 - zy2 + cX;
                            zx2 = zx * zx;
                            zy2 = zy * zy;
                            iter++;
                        }

                        // Színezés és írás közvetlenül a tömbbe
                        // y * width + x a pixel indexe a tömbben
                        pixels[y * width + x] = getColor(iter);
                    }
                });
                return null;
            }

            @Override
            protected void done() {
                isRendering = false;
                repaint(); // Kész, rajzoljuk ki a képet
            }
        }.execute();
    }

    private int getColor(int iter) {
        if (iter == MAX_ITERATIONS) return 0; // Fekete
        // Szép, folyamatos színátmenet (logaritmikus skálázás nélkül is látványos HSB-vel)
        float hue = 0.7f + (float) iter / 200f;
        return Color.HSBtoRGB(hue, 0.8f, 1.0f);
    }

    // --- Megjelenítés és Mentés ---
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (image != null) {
            g.drawImage(image, 0, 0, null);
        }

        // Info szöveg
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        if (isRendering) {
            g.setColor(Color.RED);
            g.drawString("SZÁMÍTÁS FOLYAMATBAN...", 20, 30);
        } else {
            g.drawString(String.format("Zoom: %.1f", zoom), 20, 30);
            g.drawString("Bal klikk: Nagyítás | Jobb klikk: Kicsinyítés", 20, 50);
            g.drawString("'R': Reset | 'S': Mentés", 20, 70);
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
