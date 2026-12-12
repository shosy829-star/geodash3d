import javafx.application.Application;
import javafx.animation.AnimationTimer;
import javafx.geometry.Pos;
import javafx.scene.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.text.*;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;

import javax.sound.sampled.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GeoDash3D extends Application {

    // ===== Физика =====
    static final double GRAVITY = -65;
    static final double JUMP_V = 22;
    static final double PLAYER_SIZE = 1.0;
    static final double PLAYER_REST_Y = PLAYER_SIZE / 2;

    // ===== JavaFX =====
    Group root3D, worldGroup, bgGroup, playerGroup;
    Box playerBox;
    PerspectiveCamera camera;
    SubScene subScene;
    Scene scene;
    Text hud, centerMsg;
    PointLight playerLight;

    // ===== Игрок =====
    double py = PLAYER_REST_Y, vy = 0, prevPy = PLAYER_REST_Y;
    boolean onGround = true;
    double playerRoll = 0;

    // ===== Игра =====
    double scrollZ = 0, scrollSpeed = 18, levelLength = 200;
    List<Obstacle> obstacles = new ArrayList<>();
    Level[] levels;
    int currentLevel = 0;
    boolean gameStarted = false, gameOver = false, levelWon = false;

    static final Color[] PALETTE = {
        Color.rgb(80, 200, 255), Color.rgb(180, 80, 255),
        Color.rgb(255, 100, 180), Color.rgb(255, 200, 60),
        Color.rgb(100, 255, 140), Color.rgb(255, 130, 80),
        Color.rgb(120, 200, 255), Color.rgb(255, 60, 80),
    };

    public static void main(String[] args) { launch(args); }

    @Override
    public void start(Stage stage) {
        levels = buildLevels();
        root3D = new Group();

        // Свет
        root3D.getChildren().addAll(
            new AmbientLight(Color.color(0.6, 0.6, 0.75)),
            pointLight(-15, 15, -20, Color.WHITE),
            pointLight(20, 10, 30, Color.rgb(150, 150, 255))
        );

        // Камера
        camera = new PerspectiveCamera(true);
        camera.setNearClip(0.1);
        camera.setFarClip(1000);
        camera.setFieldOfView(58);
        camera.setTranslateY(4);
        camera.setTranslateZ(-11);
        camera.setRotationAxis(Rotate.X_AXIS);
        camera.setRotate(12);

        // Звёзды
        bgGroup = new Group();
        root3D.getChildren().add(bgGroup);
        createStars();

        // Мир
        worldGroup = new Group();
        root3D.getChildren().add(worldGroup);

        // Игрок
        playerGroup = new Group();
        playerBox = new Box(PLAYER_SIZE, PLAYER_SIZE, PLAYER_SIZE);
        PhongMaterial pm = new PhongMaterial(PALETTE[0]);
        pm.setSpecularColor(Color.WHITE);
        pm.setSpecularPower(128);
        playerBox.setMaterial(pm);
        playerGroup.getChildren().add(playerBox);
        playerGroup.setTranslateY(py);

        playerLight = new PointLight(PALETTE[0]);
        playerLight.setTranslateY(1);
        playerLight.setTranslateZ(-2.5);
        playerGroup.getChildren().add(playerLight);

        root3D.getChildren().add(playerGroup);

        // SubScene
        subScene = new SubScene(root3D, 1024, 720, true, SceneAntialiasing.BALANCED);
        subScene.setCamera(camera);
        subScene.setFill(Color.rgb(15, 15, 35));

        // HUD
        hud = new Text(20, 40, "");
        hud.setFill(Color.WHITE);
        hud.setFont(Font.font("Consolas", FontWeight.BOLD, 18));
        hud.setStroke(Color.BLACK);
        hud.setStrokeWidth(0.5);

        centerMsg = new Text();
        centerMsg.setFill(Color.WHITE);
        centerMsg.setFont(Font.font("Verdana", FontWeight.BOLD, 30));
        centerMsg.setTextAlignment(TextAlignment.CENTER);
        centerMsg.setTextOrigin(javafx.geometry.VPos.CENTER);
        centerMsg.setText("GEO DASH 3D\n\n8 уровней · неон · музыка\n\nENTER — старт\nПРОБЕЛ — прыжок");

        StackPane stack = new StackPane(subScene, hud, centerMsg);
        StackPane.setAlignment(hud, Pos.TOP_LEFT);
        StackPane.setAlignment(centerMsg, Pos.CENTER);
        scene = new Scene(stack, 1024, 720);

        // Ввод
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                if (!gameStarted) startGame(0);
                else if (gameOver) startGame(currentLevel);
                else if (levelWon) nextLevel();
            }
            if (e.getCode() == KeyCode.SPACE || e.getCode() == KeyCode.UP) jump();
            if (e.getCode() == KeyCode.R && gameStarted && !levelWon) startGame(currentLevel);
        });
        scene.setOnMousePressed(e -> jump());

        stage.setScene(scene);
        stage.setTitle("Geo Dash 3D");
        stage.setResizable(false);
        stage.show();

        Synth.start();

        new AnimationTimer() {
            long last = 0;
            public void handle(long now) {
                if (last == 0) { last = now; return; }
                double dt = (now - last) / 1e9;
                last = now;
                if (dt > 0.05) dt = 0.05;
                tick(dt);
            }
        }.start();
    }

    PointLight pointLight(double x, double y, double z, Color c) {
        PointLight p = new PointLight(c);
        p.setTranslateX(x); p.setTranslateY(y); p.setTranslateZ(z);
        return p;
    }

    void createStars() {
        Random r = new Random(42);
        for (int i = 0; i < 80; i++) {
            Box s = new Box(0.2, 0.2, 0.2);
            PhongMaterial m = new PhongMaterial(Color.color(
                0.6 + r.nextDouble() * 0.4,
                0.6 + r.nextDouble() * 0.4, 1.0));
            s.setMaterial(m);
            s.setTranslateX((r.nextDouble() - 0.5) * 200);
            s.setTranslateY(r.nextDouble() * 60 - 10);
            s.setTranslateZ(r.nextDouble() * 500 - 100);
            bgGroup.getChildren().add(s);
        }
    }

    void jump() {
        if (!gameStarted || gameOver || levelWon) return;
        if (onGround) { vy = JUMP_V; onGround = false; }
    }

    void startGame(int levelIdx) {
        currentLevel = levelIdx;
        Level lvl = levels[levelIdx];
        scrollSpeed = lvl.speed;
        levelLength = lvl.length;
        scrollZ = 0;
        py = PLAYER_REST_Y;
        vy = 0;
        prevPy = py;
        onGround = true;
        playerRoll = 0;
        gameStarted = true;
        gameOver = false;
        levelWon = false;

        worldGroup.getChildren().clear();
        obstacles.clear();

        // Земля
        Box ground = new Box(30, 1, (float)(levelLength + 120));
        PhongMaterial gm = new PhongMaterial(lvl.groundColor);
        gm.setSpecularColor(lvl.accentColor);
        gm.setSpecularPower(32);
        ground.setMaterial(gm);
        ground.setTranslateY(-0.5);
        ground.setTranslateZ((levelLength + 120) / 2 - 20);
        worldGroup.getChildren().add(ground);

        // Полосы на земле
        for (double z = 0; z < levelLength + 80; z += 4) {
            Box line = new Box(30, 0.05, 0.15);
            line.setMaterial(new PhongMaterial(lvl.accentColor));
            line.setTranslateY(0.01);
            line.setTranslateZ(z);
            worldGroup.getChildren().add(line);
        }

        // Финиш
        Box finish = new Box(30, 8, 0.5);
        PhongMaterial fm = new PhongMaterial(Color.GOLD);
        fm.setSpecularColor(Color.WHITE);
        fm.setSpecularPower(128);
        finish.setMaterial(fm);
        finish.setTranslateY(4);
        finish.setTranslateZ(levelLength);
        worldGroup.getChildren().add(finish);

        // Генерация препятствий
        Random r = new Random(levelIdx * 1234L + 99);
        double z = 30;
        while (z < levelLength - 15) {
            int pattern = r.nextInt(4);
            if (pattern == 0) {
                addObstacle(z, 0.9, 1.0, 1.0, true, lvl);
                z += 15 + scrollSpeed * 0.5 + r.nextDouble() * 8;
            } else if (pattern == 1) {
                addObstacle(z, 0.9, 1.0, 1.0, true, lvl);
                addObstacle(z + 1.6, 0.9, 1.0, 1.0, true, lvl);
                z += 17 + scrollSpeed * 0.5 + r.nextDouble() * 8;
            } else if (pattern == 2) {
                addObstacle(z, 0.9, 2.0, 1.0, false, lvl);
                z += 18 + scrollSpeed * 0.5 + r.nextDouble() * 8;
            } else {
                addObstacle(z, 1.8, 1.2, 1.0, false, lvl);
                z += 18 + scrollSpeed * 0.5 + r.nextDouble() * 8;
            }
        }

        // Обновить визуал
        PhongMaterial ppm = new PhongMaterial(lvl.accentColor);
        ppm.setSpecularColor(Color.WHITE);
        ppm.setSpecularPower(128);
        playerBox.setMaterial(ppm);
        playerLight.setColor(lvl.accentColor);
        subScene.setFill(lvl.skyColor);

        centerMsg.setVisible(false);
        worldGroup.setTranslateZ(0);
        playerGroup.setTranslateY(py);
        updateHUD();
    }

    void addObstacle(double z, double w, double h, double d, boolean spike, Level lvl) {
        Box box = new Box(w, h, d);
        PhongMaterial m = new PhongMaterial(spike ? Color.rgb(255, 60, 90) : lvl.accentColor);
        m.setSpecularColor(Color.WHITE);
        m.setSpecularPower(64);
        box.setMaterial(m);
        box.setTranslateY(h / 2);
        box.setTranslateZ(z);

        Obstacle o = new Obstacle();
        o.box = box; o.w = w; o.h = h; o.d = d;
        o.spike = spike; o.localZ = z;
        obstacles.add(o);
        worldGroup.getChildren().add(box);
    }

    void nextLevel() {
        if (currentLevel + 1 < levels.length) {
            startGame(currentLevel + 1);
        } else {
            gameStarted = false;
            levelWon = false;
            gameOver = false;
            currentLevel = 0;
            centerMsg.setText("🏆 ПОБЕДА! 🏆\n\nВсе 8 уровней пройдены!\n\nENTER — начать заново");
            centerMsg.setFill(Color.GOLD);
            centerMsg.setVisible(true);
            hud.setText("");
        }
    }

    void die() {
        if (gameOver) return;
        gameOver = true;
        centerMsg.setText("GAME OVER\n\nENTER — попробовать снова");
        centerMsg.setFill(Color.RED);
        centerMsg.setVisible(true);
    }

    void tick(double dt) {
        if (!gameStarted) return;

        updatePhysics(dt);

        if (gameOver || levelWon) {
            playerGroup.setTranslateY(py);
            playerGroup.setRotationAxis(Rotate.X_AXIS);
            playerGroup.setRotate(playerRoll);
            return;
        }

        scrollZ += scrollSpeed * dt;
        worldGroup.setTranslateZ(-scrollZ);

        if (!onGround) playerRoll += 450 * dt;
        else playerRoll = Math.round(playerRoll / 90.0) * 90.0;

        playerGroup.setRotationAxis(Rotate.X_AXIS);
        playerGroup.setRotate(playerRoll);
        playerGroup.setTranslateY(py);

        checkCollisions();

        if (scrollZ >= levelLength) {
            levelWon = true;
            centerMsg.setText("УРОВЕНЬ ПРОЙДЕН!\n\nENTER — дальше");
            centerMsg.setFill(Color.LIME);
            centerMsg.setVisible(true);
            return;
        }

        updateHUD();
    }

    void updatePhysics(double dt) {
        prevPy = py;
        if (!onGround) {
            vy += GRAVITY * dt;
            py += vy * dt;
            if (py <= PLAYER_REST_Y) {
                py = PLAYER_REST_Y;
                vy = 0;
                onGround = true;
                playerRoll = Math.round(playerRoll / 90.0) * 90.0;
            }
        }
    }

    void checkCollisions() {
        double pBot = py - 0.5;
        double pTop = py + 0.5;
        for (Obstacle o : obstacles) {
            double oz = o.localZ - scrollZ;
            if (oz + o.d / 2 < -0.5) continue;
            if (oz - o.d / 2 > 0.5) continue;
            if (pBot < o.h && pTop > 0) { die(); return; }
        }
    }

    void updateHUD() {
        int pct = (int)(100 * Math.min(1, scrollZ / levelLength));
        hud.setText(levels[currentLevel].name + "  |  " + pct + "%  |  скорость " + (int)scrollSpeed);
    }

    Level[] buildLevels() {
        String[] names = {"НЕОН", "ПУЛЬС", "ЛАБИРИНТ", "СКОРОСТЬ",
                          "КОСМОС", "ОГОНЬ", "ЛЁД", "ФИНАЛ"};
        Level[] arr = new Level[names.length];
        for (int i = 0; i < names.length; i++) {
            Level l = new Level();
            l.name = "Уровень " + (i + 1) + ": " + names[i];
            l.length = 180 + i * 55;
            l.speed = 16 + i * 2;
            l.accentColor = PALETTE[i % PALETTE.length];
            l.groundColor = l.accentColor.darker().darker();
            l.skyColor = Color.rgb(15 + i * 3, 15 + i * 5, 35 + i * 8);
            arr[i] = l;
        }
        return arr;
    }

    static class Level {
        String name;
        double length, speed;
        Color accentColor, groundColor, skyColor;
    }

    static class Obstacle {
        Box box;
        double w, h, d, localZ;
        boolean spike;
    }

    // =================================================================
    // === ВСТРОЕННЫЙ СИНТЕЗАТОР ОРИГИНАЛЬНОЙ МУЗЫКИ ===================
    // =================================================================
    public static class Synth {
        static final int SR = 44100;
        static SourceDataLine line;
        static volatile boolean running = false;
        static final float VOLUME = 0.35f;

        public static void start() {
            if (running) return;
            running = true;
            Thread t = new Thread(Synth::loop);
            t.setDaemon(true);
            t.start();
        }

        static void loop() {
            try {
                AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
                line = AudioSystem.getSourceDataLine(fmt);
                line.open(fmt, SR * 4);
                line.start();
                int loopCount = 0;
                while (running) {
                    byte[] buf = generateLoop(loopCount++);
                    line.write(buf, 0, buf.length);
                }
            } catch (Exception e) {
                System.err.println("Audio unavailable: " + e.getMessage());
            }
        }

        static double freq(int midi) {
            return 440.0 * Math.pow(2, (midi - 69) / 12.0);
        }

        static void tone(double[] buf, double t0, double dur, double f, double amp, String wave) {
            int s = (int)(t0 * SR);
            int e = (int)((t0 + dur) * SR);
            for (int i = s; i < e && i < buf.length; i++) {
                double t = (i - s) / (double)SR;
                double env = Math.exp(-t * 6);
                if (t < 0.005) env *= t / 0.005;
                double v;
                switch (wave) {
                    case "saw":    v = 2 * (t * f - Math.floor(t * f + 0.5)); break;
                    case "square": v = Math.signum(Math.sin(2 * Math.PI * f * t)); break;
                    case "tri":    v = 2 * Math.abs(2 * (t * f - Math.floor(t * f + 0.5))) - 1; break;
                    default:       v = Math.sin(2 * Math.PI * f * t);
                }
                buf[i] += v * amp * env;
            }
        }

        static void kick(double[] buf, double t0, double amp) {
            int s = (int)(t0 * SR);
            int d = (int)(0.2 * SR);
            for (int i = 0; i < d && s + i < buf.length; i++) {
                double t = i / (double)SR;
                double f = 160 * Math.exp(-t * 30) + 45;
                buf[s + i] += Math.sin(2 * Math.PI * f * t) * amp * Math.exp(-t * 16);
            }
        }

        static void hat(double[] buf, double t0, double amp) {
            int s = (int)(t0 * SR);
            int d = (int)(0.04 * SR);
            Random r = new Random();
            for (int i = 0; i < d && s + i < buf.length; i++) {
                double t = i / (double)SR;
                buf[s + i] += (r.nextDouble() * 2 - 1) * amp * Math.exp(-t * 90);
            }
        }

        static void snare(double[] buf, double t0, double amp) {
            int s = (int)(t0 * SR);
            int d = (int)(0.1 * SR);
            Random r = new Random();
            for (int i = 0; i < d && s + i < buf.length; i++) {
                double t = i / (double)SR;
                buf[s + i] += (r.nextDouble() * 2 - 1) * amp * Math.exp(-t * 40);
            }
        }

        static byte[] generateLoop(int loopCount) {
            double[] buf = new double[SR * 8];
            int[][] chords = {
                {45, 57, 60, 64}, // Am
                {41, 53, 57, 60}, // F
                {48, 60, 64, 67}, // C
                {43, 55, 59, 62}  // G
            };
            int[] lead = {69, 72, 74, 76, 79, 81, 84};
            double bar = 2.0;

            for (int b = 0; b < 4; b++) {
                double barStart = b * bar;
                int[] ch = chords[b];
                int root = ch[0];

                for (int q = 0; q < 8; q++)
                    tone(buf, barStart + q * 0.25, 0.22, freq(root), 0.28, "saw");

                for (int note : ch)
                    tone(buf, barStart, bar - 0.1, freq(note + 12), 0.08, "tri");

                int[] melody = {0, 2, 4, 3, 2, 4, 5, 4};
                for (int e = 0; e < 8; e++) {
                    int idx = (melody[e] + b * 2 + loopCount) % lead.length;
                    tone(buf, barStart + e * 0.25, 0.18, freq(lead[idx]), 0.13, "square");
                }

                kick(buf, barStart, 0.55);
                kick(buf, barStart + 1.0, 0.55);
                snare(buf, barStart + 0.5, 0.25);
                snare(buf, barStart + 1.5, 0.25);
                for (int e = 0; e < 8; e++)
                    hat(buf, barStart + e * 0.25, e % 2 == 0 ? 0.12 : 0.07);
            }

            byte[] out = new byte[buf.length * 2];
            for (int i = 0; i < buf.length; i++) {
                double s = Math.max(-1, Math.min(1, buf[i] * VOLUME));
                int v = (int)(s * 32767);
                out[i * 2] = (byte)(v & 0xFF);
                out[i * 2 + 1] = (byte)((v >> 8) & 0xFF);
            }
            return out;
        }
    }
}