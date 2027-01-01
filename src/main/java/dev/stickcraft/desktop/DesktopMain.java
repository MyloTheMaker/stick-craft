package dev.stickcraft.desktop;

import dev.stickcraft.rig.StickProfile;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Your stick figure on the real desktop: a see-through window over everything else. The game starts this as a program of its own
 * (so it can't slow the game down), and double-clicking the mod's jar starts it without the game.
 * To the game it says READY, PIXELS n (earned so far) and HOME; the game says QUIT.
 */
public final class DesktopMain {
    private DesktopMain() {}

    public static void main(String[] args) throws Exception {
        // plain drawing is the quick way for see-through windows on Windows
        System.setProperty("sun.java2d.d3d", "false"); System.setProperty("sun.java2d.noddraw", "true"); System.setProperty("java.awt.headless", "false");
        List<String> a = Arrays.asList(args);
        int s = a.indexOf("--session"), t = a.indexOf("--selftest");
        boolean fromGame = s >= 0;
        File dir = fromGame ? new File(a.get(s + 1)) : new File(System.getProperty("user.home"), ".stickcraft");
        dir.mkdirs();
        if (a.contains("--restore")) { // after a crash: make sure the icons are to be seen
            try { ((Desk.Windows) Class.forName("dev.stickcraft.desktop.Win").getDeclaredConstructor().newInstance()).hideIcons(false); } catch (Throwable e) { /* not Windows */ }
            return;
        }
        if (!fromGame && t < 0 && System.getProperty("stick.again") == null && restartWithJna(args)) return;
        File test = t >= 0 ? new File(a.get(t + 1)) : null;
        SwingUtilities.invokeAndWait(() -> new DesktopMain().start(dir, fromGame, test));
    }

    /** Double-clicked: Minecraft's own folder has the library that can see windows, if it's there. */
    private static boolean restartWithJna(String[] args) {
        try {
            if (!System.getProperty("os.name").startsWith("Windows")) return false;
            File libs = new File(System.getenv("APPDATA"), ".minecraft/libraries/net/java/dev/jna/jna");
            File jna = null;
            File[] vs = libs.listFiles();
            if (vs != null) for (File v : vs) { File[] js = v.listFiles((d, n) -> n.endsWith(".jar")); if (js != null && js.length > 0) jna = js[0]; }
            if (jna == null) return false;
            String me = new File(DesktopMain.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getPath();
            List<String> cmd = new ArrayList<>(List.of(new File(System.getProperty("java.home"), "bin/javaw.exe").getPath(), "-Dstick.again=1", "-cp", me + File.pathSeparator + jna, DesktopMain.class.getName()));
            cmd.addAll(Arrays.asList(args));
            new ProcessBuilder(cmd).inheritIO().start();
            return true;
        } catch (Exception e) { return false; }
    }

    private Desk desk;
    private JFrame frame;
    private java.awt.image.BufferedImage frameImage;
    private File dir;
    private long last = System.nanoTime();
    private int told = -1;
    private boolean bye;

    private void start(File dir, boolean fromGame, File test) {
        this.dir = dir;
        Assets.from(dir); Tile.load();
        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle b = gc.getBounds();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        boolean clear = gc.getDevice().isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        desk = new Desk(b.width, b.height - 1, b.height - Math.max(1, in.bottom));
        desk.scale = gc.getDefaultTransform().getScaleX(); desk.left0 = b.x; desk.top0 = b.y;
        StickProfile p = null;
        try { p = StickProfile.parse(Files.readString(new File(dir, "profile.txt").toPath(), StandardCharsets.UTF_8)); } catch (Exception ignored) { /* the first time */ }
        try { desk.fire = Files.readString(new File(dir, "powers.txt").toPath()).contains("fire"); } catch (Exception ignored) { /* none yet */ }
        desk.spawnMe(p == null ? StickProfile.preset(0) : p);
        File saved = new File(dir, "desktop.dat");
        if (test == null) desk.open(saved);
        desk.onHome = () -> SwingUtilities.invokeLater(this::leave);
        desk.onRest = () -> rest();
        if (System.getProperty("os.name").startsWith("Windows")) try { desk.windows = (Desk.Windows) Class.forName("dev.stickcraft.desktop.Win").getDeclaredConstructor().newInstance(); }
        catch (Throwable e) { System.err.println("No window list here (" + e + "); only the floor to stand on."); }

        if (desk.windows != null) {
            desk.windows.hideIcons(false); // in case last time ended badly
            Runtime.getRuntime().addShutdownHook(new Thread(() -> { if (!bye) desk.windows.hideIcons(false); }));
        }

        frame = new JFrame("StickCraft");
        frame.setUndecorated(true);
        frame.setType(Window.Type.UTILITY);
        frame.setAlwaysOnTop(true);
        frame.setBackground(clear ? new Color(0, 0, 0, 0) : new Color(0x2B3A55));
        frame.setBounds(b.x, b.y, b.width, b.height - 1);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { leave(); }
            @Override public void windowDeactivated(WindowEvent e) { rest(); }
        });
        JComponent view = new JComponent() {
            @Override protected void paintComponent(Graphics g0) {
                // drawn out of sight first, then put up in one go, so that it can't flicker
                double k = ((Graphics2D) g0).getTransform().getScaleX();
                int pw = (int) Math.ceil(getWidth() * k), ph = (int) Math.ceil(getHeight() * k);
                if (frameImage == null || frameImage.getWidth() != pw || frameImage.getHeight() != ph) frameImage = new java.awt.image.BufferedImage(pw, ph, java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
                Rectangle c = g0.getClipBounds();
                Graphics2D g = frameImage.createGraphics(); g.scale(k, k); g.clip(c);
                if (clear) {
                    // all but see-through while you play, so that clicks come here; fully while you don't, so that they reach your desktop
                    g.setComposite(AlphaComposite.Src); g.setColor(new Color(0, 0, 0, desk.playing ? 1 : 0)); g.fillRect(c.x, c.y, c.width, c.height); g.setComposite(AlphaComposite.SrcOver);
                } else { g.setColor(new Color(0x2B3A55)); g.fillRect(c.x, c.y, c.width, c.height); }
                desk.paint(g); g.dispose();
                Graphics2D out = (Graphics2D) g0.create();
                out.setComposite(AlphaComposite.Src); out.scale(1 / k, 1 / k); out.drawImage(frameImage, 0, 0, null); out.dispose();
            }
        };
        view.setOpaque(false); view.setPreferredSize(new Dimension(b.width, b.height)); view.setFocusable(true); view.setFocusTraversalKeysEnabled(false);
        frame.setContentPane(view);
        MouseAdapter m = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { desk.mouse(e.getX(), e.getY()); if (desk.press(e.getButton(), true)) play(); }
            @Override public void mouseReleased(MouseEvent e) { desk.mouse(e.getX(), e.getY()); if (desk.press(e.getButton(), false)) play(); }
            @Override public void mouseWheelMoved(MouseWheelEvent e) { if (desk.playing) desk.wheel(e.getWheelRotation()); }
        };
        view.addMouseListener(m); view.addMouseWheelListener(m);
        view.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.isControlDown() && e.getKeyCode() == KeyEvent.VK_V) { paste(); return; }
                if (desk.playing) desk.key(e.getKeyCode(), true);
            }
            @Override public void keyReleased(KeyEvent e) { if (desk.playing) desk.key(e.getKeyCode(), false); }
        });
        frame.setVisible(true);
        view.requestFocusInWindow();
        play();

        if (desk.windows != null) {
            Thread t = new Thread(() -> {
                while (!bye) {
                    try {
                        List<Desk.Pane> out = new ArrayList<>();
                        for (Desk.Pane q : desk.windows.list()) out.add(new Desk.Pane(q.id(), q.x() / desk.scale - b.x, q.y() / desk.scale - b.y, q.w() / desk.scale, q.h() / desk.scale, q.max()));
                        if (!out.equals(desk.panes)) desk.panes = out;
                        Thread.sleep(out.isEmpty() ? 250 : 25);
                    } catch (InterruptedException e) { return; } catch (Throwable e) { System.err.println("Lost sight of the windows: " + e); return; }
                }
            }, "windows");
            t.setDaemon(true); t.start();
        }
        if (fromGame) {
            Thread t = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) { String l; while ((l = r.readLine()) != null) if (l.equals("QUIT")) break; } catch (Exception ignored) { /* the game is gone */ }
                SwingUtilities.invokeLater(this::leave);
            }, "game");
            t.setDaemon(true); t.start();
        }
        new Timer(16, e -> {
            long now = System.nanoTime();
            double dt = Math.min(0.06, (now - last) / 1e9); last = now;
            PointerInfo pi = MouseInfo.getPointerInfo();
            if (pi != null && test == null) { Point q = pi.getLocation(); desk.mouse(q.x - b.x, q.y - b.y); }
            desk.tick(dt);
            if (desk.pixels != told) { told = desk.pixels; say("PIXELS " + told); }
            view.repaint(desk.changed());
        }).start();
        say("READY");
        if (test != null) selfTest(test);
    }

    private static void say(String s) { System.out.println(s); System.out.flush(); }

    private void play() { if (!desk.playing) { desk.play(true); frame.toFront(); frame.requestFocus(); frame.getContentPane().requestFocusInWindow(); } }
    private void rest() { if (desk.playing) { desk.play(false); desk.say("Click me to play again!"); } }

    private void paste() {
        try {
            StickProfile p = StickProfile.parse((String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor));
            if (p != null) { desk.me.look = desk.allowed(p); desk.say("New look!"); Files.writeString(new File(dir, "profile.txt").toPath(), p.code()); } else desk.say("That's not a STICK code");
        } catch (Exception e) { desk.say("That's not a STICK code"); }
    }

    private void leave() {
        if (bye) return;
        bye = true;
        desk.giveIcons();
        desk.save(new File(dir, "desktop.dat"));
        say("PIXELS " + desk.pixels); say("HOME");
        System.exit(0);
    }

    /** Plays by itself for a few seconds, takes pictures of the real screen and says what it saw. For the build's check on Windows. */
    private void selfTest(File out) {
        new Thread(() -> {
            int code = 1;
            try {
                out.mkdirs();
                Robot robot = new Robot();
                Rectangle all = new Rectangle(frame.getBounds());
                Thread.sleep(1500);
                SwingUtilities.invokeAndWait(() -> { play(); desk.toggleCrew(); desk.mouse(desk.w / 2.0 + 250, desk.floor - 200); });
                for (int i = 0; i < 6; i++) { int n = i; SwingUtilities.invokeAndWait(() -> { for (int k = 0; k <= n; k++) desk.place(12 + n, desk.rows - 1 - k, Tile.ALL[(n * 3 + k) % 17], null); }); Thread.sleep(150); }
                SwingUtilities.invokeAndWait(() -> { desk.use(3); for (int i = 0; i < 60; i++) desk.pen(200 + i * 6, desk.floor - 260 - Math.sin(i / 9.0) * 60, false); });
                Thread.sleep(1200);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "1-play.png"));
                SwingUtilities.invokeAndWait(() -> { desk.toggleWaves(); desk.rival(desk.w - 200, 2.1); });
                Thread.sleep(3500);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "2-waves.png"));
                // does it ever flicker? a block that stays put has to be there every time
                int gone = 0; Rectangle spot = new Rectangle(all.x + 14 * Desk.B + 4, all.y + desk.floor - Desk.B + 4, 24, 24); java.awt.image.BufferedImage first = robot.createScreenCapture(spot);
                for (int i = 0; i < 40; i++) { java.awt.image.BufferedImage now = robot.createScreenCapture(spot); int off = 0; for (int q = 0; q < 24 * 24; q++) if (now.getRGB(q % 24, q / 24) != first.getRGB(q % 24, q / 24)) off++; if (off > 60) gone++; Thread.sleep(23); }
                say("frames where a block was missing: " + gone + " of 40");
                SwingUtilities.invokeAndWait(() -> { desk.toggleWaves(); rest(); });
                if (!desk.panes.isEmpty()) { Desk.Pane p = desk.panes.get(0); SwingUtilities.invokeAndWait(() -> { desk.me.x = p.x() + p.w() / 2; desk.me.y = Math.max(60, p.y() - 30); desk.me.vx = desk.me.vy = 0; }); }
                Thread.sleep(1000);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "3-rest.png"));
                say("icons: " + desk.icons.size());
                for (Icon i : desk.icons) say("  " + i.name + " " + (int) i.x + "," + (int) i.y + " size " + (int) i.size);
                if (!desk.icons.isEmpty()) {
                    Icon i = desk.icons.get(0); double ox = i.x, oy = i.y;
                    SwingUtilities.invokeAndWait(() -> { play(); i.x = 640; i.y = 300; }); Thread.sleep(700);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "4-icon-moving.png"));
                    SwingUtilities.invokeAndWait(this::rest); Thread.sleep(1200);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "5-icon-moved.png"));
                    SwingUtilities.invokeAndWait(() -> { play(); say("Windows now has it at " + (int) i.x + "," + (int) i.y); desk.tidy(); rest(); play(); say("and back at " + (int) i.x + "," + (int) i.y + ", was " + (int) ox + "," + (int) oy); rest(); });
                }
                say("windows seen: " + desk.panes.size() + " " + desk.panes);
                say("standing on a window: " + (desk.me.standing != null) + " at " + (int) desk.me.x + "," + (int) desk.me.y);
                say("scale " + desk.scale + ", floor " + desk.floor + " of " + all.height);
                code = 0;
            } catch (Throwable e) { e.printStackTrace(); }
            System.exit(code);
        }).start();
    }
}
