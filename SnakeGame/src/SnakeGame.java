import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class SnakeGame extends JFrame {
    public SnakeGame() {
        this.add(new GamePanel());
        this.setTitle("🐍 Snake – Arcade Pro Edition");
        this.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        this.setResizable(false);
        this.pack();
        this.setVisible(true);
        this.setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        new SnakeGame();
    }
}

class GamePanel extends JPanel implements ActionListener {
    static final int WIDTH = 900, HEIGHT = 700, BLOCK = 20, BORDER = 60;
    static final int GAME_WIDTH = ((WIDTH - 2 * BORDER) / BLOCK) * BLOCK;
    static final int GAME_HEIGHT = ((HEIGHT - 2 * BORDER) / BLOCK) * BLOCK;

    // Game Objects
    int x, y, dx, dy;
    ArrayList<Point> snake = new ArrayList<>();
    ArrayList<Point> obstacles = new ArrayList<>();
    ArrayList<Particle> particles = new ArrayList<>();

    int length, score, high_score, level, foodsEaten;
    int appleX, appleY, powerX, powerY;
    boolean powerActive = false, isGhost = false;
    long powerEndTime = 0, lastEatTime = 0;
    int speedDelay, comboMultiplier = 1;

    boolean started = false, gameOver = false, showLevelUp = false;
    int shakeFrames = 0;

    Timer timer;
    Random random = new Random();
    String HIGHSCORE_FILE = "highscore.txt";

    GamePanel() {
        this.setPreferredSize(new Dimension(WIDTH, HEIGHT));
        this.setBackground(new Color(10, 15, 20));
        this.setFocusable(true);
        this.addKeyListener(new MyKeyAdapter());
        loadHighScore();
        initGame();
    }

    private void initGame() {
        x = BORDER + (GAME_WIDTH / 2 / BLOCK) * BLOCK;
        y = BORDER + (GAME_HEIGHT / 2 / BLOCK) * BLOCK;
        dx = dy = 0;
        snake.clear();
        snake.add(new Point(x, y));
        particles.clear();
        length = 1; score = 0; level = 1; foodsEaten = 0;
        speedDelay = 140;
        gameOver = false; started = false; powerActive = false; isGhost = false;

        generateMaze(level);
        newApple();
        if (timer != null) timer.stop();
        timer = new Timer(speedDelay, this);
        timer.start();
    }

    private void generateMaze(int lvl) {
        obstacles.clear();
        // Dynamic Maze Logic: Generates Crosses and Tunnels based on level
        for (int i = 0; i < lvl + 2; i++) {
            int cx = BORDER + random.nextInt(GAME_WIDTH / BLOCK) * BLOCK;
            int cy = BORDER + random.nextInt(GAME_HEIGHT / BLOCK) * BLOCK;
            if (Math.abs(cx - x) < 100 && Math.abs(cy - y) < 100) continue;

            for (int j = -2; j <= 2; j++) {
                if (random.nextBoolean()) obstacles.add(new Point(cx + (j * BLOCK), cy));
                if (random.nextBoolean()) obstacles.add(new Point(cx, cy + (j * BLOCK)));
            }
        }
    }

    private void spawnParticles(int tx, int ty, Color c) {
        for (int i = 0; i < 10; i++) {
            particles.add(new Particle(tx + 10, ty + 10, c));
        }
    }

    private void newApple() {
        do {
            appleX = BORDER + random.nextInt(GAME_WIDTH / BLOCK) * BLOCK;
            appleY = BORDER + random.nextInt(GAME_HEIGHT / BLOCK) * BLOCK;
        } while (isOccupied(appleX, appleY));

        if (level >= 2 && random.nextInt(4) == 0) { // 25% chance for Power-Up
            do {
                powerX = BORDER + random.nextInt(GAME_WIDTH / BLOCK) * BLOCK;
                powerY = BORDER + random.nextInt(GAME_HEIGHT / BLOCK) * BLOCK;
            } while (isOccupied(powerX, powerY));
            powerActive = true;
        }
    }

    private boolean isOccupied(int tx, int ty) {
        for (Point p : obstacles) if (p.x == tx && p.y == ty) return true;
        for (Point p : snake) if (p.x == tx && p.y == ty) return true;
        return false;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (shakeFrames > 0) {
            g2.translate(random.nextInt(8) - 4, random.nextInt(8) - 4);
            shakeFrames--;
        }

        // 1. BG
        g2.setPaint(new GradientPaint(0, 0, new Color(20, 25, 35), 0, HEIGHT, Color.BLACK));
        g2.fillRect(0, 0, WIDTH, HEIGHT);



// 3. Obstacles
        for (Point p : obstacles) {
            // 1st: Draw the shadow (this sets color to transparent black)
            drawShadow(g2, p.x, p.y);

            // 2nd: Explicitly set the color back to Purple for the block
            g2.setColor(new Color(160, 32, 240));
            g2.fillRoundRect(p.x, p.y, BLOCK - 1, BLOCK - 1, 5, 5);
        }

        // 3. Apple
        g2.setColor(new Color(255, 215, 0));
        g2.fillOval(appleX, appleY, BLOCK, BLOCK);

        // 4. Power-Up
        if (powerActive) {
            g2.setColor(Color.CYAN);
            g2.fillOval(powerX, powerY, BLOCK, BLOCK);
        }

        // 5. Snake
        for (int i = 0; i < snake.size(); i++) {
            Point p = snake.get(i);
            if (isGhost) g2.setColor(new Color(0, 255, 255, 150));
            else g2.setColor(i == snake.size() - 1 ? new Color(0, 255, 100) : new Color(0, 150, 50));
            g2.fillRoundRect(p.x, p.y, BLOCK - 1, BLOCK - 1, 8, 8);
        }

        // 6. Particles
        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.update();
            if (p.alpha <= 0) it.remove();
            else p.draw(g2);
        }

        drawHUD(g2);
        if (showLevelUp) drawStatus(g2, "LEVEL UP!", Color.GREEN);
        if (isGhost) drawStatus(g2, "GHOST MODE!", Color.CYAN);
        if (!started) showOverlay(g2, "ARCADE PRO", "Arrows to Start");
        if (gameOver) showOverlay(g2, "CRASHED!", "Press R to Retry");
    }

    private void drawShadow(Graphics2D g2, int x, int y) {
        g2.setColor(new Color(0, 0, 0, 120));
        g2.fillRoundRect(x + 3, y + 3, BLOCK, BLOCK, 6, 6);
    }

    private void drawHUD(Graphics2D g2) {
        g2.setColor(new Color(0,0,0,180));
        g2.fillRoundRect(BORDER + 10, BORDER + 10, 180, 85, 12, 12);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Monospaced", Font.BOLD, 18));
        g2.drawString("SCORE: " + score, BORDER + 20, BORDER + 35);
        if (comboMultiplier > 1) g2.drawString("COMBO: x" + comboMultiplier, BORDER + 20, BORDER + 55);
        g2.drawString("LEVEL: " + level, BORDER + 20, BORDER + 75);
    }

    private void drawStatus(Graphics2D g2, String text, Color c) {
        g2.setColor(c);
        g2.setFont(new Font("Arial", Font.BOLD, 30));
        g2.drawString(text, WIDTH/2 - g2.getFontMetrics().stringWidth(text)/2, 40);
    }

    private void showOverlay(Graphics2D g2, String title, String sub) {
        g2.setColor(new Color(0, 0, 0, 220));
        g2.fillRect(0, 0, WIDTH, HEIGHT);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial", Font.BOLD, 60));
        g2.drawString(title, WIDTH/2 - g2.getFontMetrics().stringWidth(title)/2, HEIGHT/2);
        g2.setFont(new Font("Arial", Font.PLAIN, 20));
        g2.drawString(sub, WIDTH/2 - g2.getFontMetrics().stringWidth(sub)/2, HEIGHT/2 + 50);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        if (started && !gameOver) {
            // Check Ghost Mode Expiry
            if (isGhost && System.currentTimeMillis() > powerEndTime) isGhost = false;

            int nX = x + dx, nY = y + dy;
            if (nX < BORDER) nX = BORDER + GAME_WIDTH - BLOCK; else if (nX >= BORDER + GAME_WIDTH) nX = BORDER;
            if (nY < BORDER) nY = BORDER + GAME_HEIGHT - BLOCK; else if (nY >= BORDER + GAME_HEIGHT) nY = BORDER;

            Point head = new Point(nX, nY);
            boolean hit = false;
            if (!isGhost) {
                for (Point p : obstacles) if (p.equals(head)) hit = true;
                for (Point p : snake) if (p.equals(head)) hit = true;
            }

            if (hit) {
                gameOver = true; shakeFrames = 15;
                if (score > high_score) saveHighScore();
                timer.stop();
            } else {
                x = nX; y = nY;
                snake.add(head);
                if (x == appleX && y == appleY) {
                    long now = System.currentTimeMillis();
                    comboMultiplier = (now - lastEatTime < 2000) ? 2 : 1;
                    lastEatTime = now;
                    score += 10 * comboMultiplier; foodsEaten++; length++;
                    spawnParticles(x, y, Color.YELLOW);
                    if (foodsEaten >= 5) triggerLevelUp();
                    newApple();
                }
                if (powerActive && x == powerX && y == powerY) {
                    isGhost = true; powerActive = false;
                    powerEndTime = System.currentTimeMillis() + 5000;
                    spawnParticles(x, y, Color.CYAN);
                }
                while (snake.size() > length) snake.remove(0);
            }
        }
        repaint();
    }

    private void triggerLevelUp() {
        level++; foodsEaten = 0; showLevelUp = true; shakeFrames = 10;
        generateMaze(level);
        new Timer(1000, e -> showLevelUp = false).start();
    }

    private void loadHighScore() {
        try (BufferedReader br = new BufferedReader(new FileReader(HIGHSCORE_FILE))) {
            high_score = Integer.parseInt(br.readLine());
        } catch (Exception e) { high_score = 0; }
    }

    private void saveHighScore() {
        high_score = score;
        try (PrintWriter pw = new PrintWriter(new FileWriter(HIGHSCORE_FILE))) { pw.println(high_score); } catch (Exception e) {}
    }

    private class MyKeyAdapter extends KeyAdapter {
        @Override
        public void keyPressed(KeyEvent e) {
            int k = e.getKeyCode();
            if (gameOver && k == KeyEvent.VK_R) initGame();
            if (k == KeyEvent.VK_LEFT && dx == 0) { dx = -BLOCK; dy = 0; started = true; }
            else if (k == KeyEvent.VK_RIGHT && dx == 0) { dx = BLOCK; dy = 0; started = true; }
            else if (k == KeyEvent.VK_UP && dy == 0) { dy = -BLOCK; dx = 0; started = true; }
            else if (k == KeyEvent.VK_DOWN && dy == 0) { dy = BLOCK; dx = 0; started = true; }
        }
    }
}

class Particle {
    double x, y, vx, vy;
    int alpha = 255;
    Color color;

    Particle(int x, int y, Color c) {
        this.x = x; this.y = y; this.color = c;
        this.vx = (Math.random() - 0.5) * 6;
        this.vy = (Math.random() - 0.5) * 6;
    }

    void update() {
        x += vx; y += vy;
        alpha -= 10;
    }

    void draw(Graphics2D g2) {
        g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
        g2.fillRect((int)x, (int)y, 4, 4);
    }
}