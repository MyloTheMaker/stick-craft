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
        if (a.contains("--world")) world = "desktop-" + a.get(a.indexOf("--world") + 1) + ".dat";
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

    private Desk desk; private double ui; private Rectangle all; private Desk.Windows windows;
    private static String world = "desktop.dat";
    private JFrame frame;
    private java.awt.image.BufferedImage frameImage;
    private File dir;
    private long last = System.nanoTime();
    private int told = -1;
    private volatile boolean bye;
    /** When each frame came; only for the check. */
    private final List<Long> beats = new ArrayList<>();

    private void start(File dir, boolean fromGame, File test) {
        this.dir = dir;
        Assets.from(dir); Tile.load();
        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle b = gc.getBounds();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        boolean clear = gc.getDevice().isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        double dpi = gc.getDefaultTransform().getScaleX();
        if (System.getProperty("os.name").startsWith("Windows")) try { windows = (Desk.Windows) Class.forName("dev.stickcraft.desktop.Win").getDeclaredConstructor().newInstance(); }
        catch (Throwable e) { System.err.println("No window list here (" + e + "); only the floor to stand on."); }
        // one icon is one block
        int icon = windows == null ? 0 : windows.iconSize();
        ui = Math.max(0.75, Math.min(4, (icon > 0 ? icon / dpi : 48) / Desk.B));
        // every screen that is drawn at the same scale, side by side as you have them
        all = new Rectangle(b);
        List<Rectangle> screens = new ArrayList<>(List.of(b)); List<Integer> floors = new ArrayList<>(List.of(b.y + b.height - Math.max(1, in.bottom)));
        for (java.awt.GraphicsDevice d : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            GraphicsConfiguration c = d.getDefaultConfiguration(); Rectangle q = c.getBounds();
            if (screens.contains(q) || Math.abs(c.getDefaultTransform().getScaleX() - dpi) > 0.01) continue;
            screens.add(q); floors.add(q.y + q.height - Toolkit.getDefaultToolkit().getScreenInsets(c).bottom); all = all.union(q);
        }
        if (screens.size() == 1) all.height -= 1; // one that fills the whole screen exactly is treated as a game
        List<Desk.Area> areas = new ArrayList<>();
        for (int i = 0; i < screens.size(); i++) { Rectangle q = screens.get(i); areas.add(new Desk.Area((q.x - all.x) / ui, (q.y - all.y) / ui, Math.ceil(q.width / ui), (floors.get(i) - all.y) / ui)); }
        desk = new Desk((int) (all.width / ui), (int) Math.ceil(all.height / ui), (int) ((floors.get(0) - all.y) / ui), areas, ui * dpi);
        desk.ui = ui; desk.hudX = b.x - all.x; desk.hudY = b.y - all.y; desk.hudW = b.width;
        desk.scale = dpi * ui; desk.left0 = all.x / ui; desk.top0 = all.y / ui; desk.windows = windows;
        StickProfile p = null;
        try { p = StickProfile.parse(Files.readString(new File(dir, "profile.txt").toPath(), StandardCharsets.UTF_8)); } catch (Exception ignored) { /* the first time */ }
        try { desk.fire = Files.readString(new File(dir, "powers.txt").toPath()).contains("fire"); } catch (Exception ignored) { /* none yet */ }
        desk.set = Settings.load(new File(dir, "settings.txt")); Synth.muted = !desk.set.sound; if (test != null) desk.set.tips = false;
        desk.spawnMe(p == null ? StickProfile.preset(0) : p);
        File saved = new File(dir, world);
        desk.onIcons = this::files; desk.onApp = this::app;
        desk.tell = l -> { if (l.startsWith("OUT ") || l.startsWith("HOLD ") || l.startsWith("OPEN ") || l.equals("INVENTORY")) { if (windows != null) windows.letOthersFront(); } say(l); };
        if (fromGame) desk.real = true; else desk.stock();
        if (test == null && !desk.open(saved)) { desk.seed = System.nanoTime(); say("LOST"); }
        desk.onHome = () -> SwingUtilities.invokeLater(this::leave);
        desk.onRest = () -> rest();
        if (desk.windows != null) {
            desk.windows.hideIcons(false); // in case last time ended badly
            Runtime.getRuntime().addShutdownHook(new Thread(() -> { if (!bye) desk.windows.hideIcons(false); }));
        }

        frame = new JFrame("StickCraft");
        frame.setUndecorated(true);
        frame.setType(Window.Type.UTILITY);
        frame.setAlwaysOnTop(true);
        frame.setBackground(clear ? new Color(0, 0, 0, 0) : new Color(0x2B3A55));
        frame.setBounds(all);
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
                g.scale(DesktopMain.this.ui, DesktopMain.this.ui); desk.paint(g); g.dispose();
                Graphics2D out = (Graphics2D) g0.create();
                out.setComposite(AlphaComposite.Src); out.scale(1 / k, 1 / k); out.drawImage(frameImage, 0, 0, null); out.dispose();
            }
        };
        view.setOpaque(false); view.setPreferredSize(new Dimension(all.width, all.height)); view.setFocusable(true); view.setFocusTraversalKeysEnabled(false);
        frame.setContentPane(view);
        MouseAdapter m = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { desk.mouse(e.getX() / ui, e.getY() / ui); if (desk.press(e.getButton(), true)) play(); }
            @Override public void mouseReleased(MouseEvent e) { desk.mouse(e.getX() / ui, e.getY() / ui); if (desk.press(e.getButton(), false)) play(); }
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
                        for (Desk.Pane q : desk.windows.list()) out.add(new Desk.Pane(q.id(), q.x() / desk.scale - desk.left0, q.y() / desk.scale - desk.top0, q.w() / desk.scale, q.h() / desk.scale, q.max()));
                        if (!out.equals(desk.apps.raw)) desk.apps.raw = out;
                        Thread.sleep(out.isEmpty() ? 250 : 25);
                    } catch (InterruptedException e) { return; } catch (Throwable e) { System.err.println("Lost sight of the windows: " + e); return; }
                }
            }, "windows");
            t.setDaemon(true); t.start();
        }
        if (fromGame) {
            Thread t = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) { String l; while ((l = r.readLine()) != null) { if (l.equals("QUIT")) break; String line = l; if (l.startsWith("INV\t")) SwingUtilities.invokeLater(() -> desk.inventory(line.substring(4))); else if (l.startsWith("ARMOR\t")) SwingUtilities.invokeLater(() -> desk.armor(line.substring(6))); else if (l.startsWith("EXTRAS\t")) SwingUtilities.invokeLater(() -> desk.extras(line.substring(7))); else if (l.startsWith("NOPE\t")) SwingUtilities.invokeLater(() -> desk.nope(line.substring(5))); else if (l.equals("GONE")) SwingUtilities.invokeLater(this::gone); else if (l.startsWith("BACK\t")) SwingUtilities.invokeLater(this::back); else if (l.equals("PANEL")) SwingUtilities.invokeLater(() -> { desk.pause(true); frame.setAlwaysOnTop(false); frame.toBack(); }); else if (l.equals("PLAY")) SwingUtilities.invokeLater(() -> { desk.pause(false); front(8); play(); }); } } catch (Exception ignored) { /* the game is gone */ }
                SwingUtilities.invokeLater(this::leave);
            }, "game");
            t.setDaemon(true); t.start();
        }
        Runnable frameOnce = () -> {
            if (away) return;
            long now = System.nanoTime(); if (test != null) beats.add(now);
            double dt = Math.min(0.06, (now - last) / 1e9); last = now;
            PointerInfo pi = MouseInfo.getPointerInfo();
            if (pi != null && test == null) { Point q = pi.getLocation(); desk.mouse((q.x - all.x) / ui, (q.y - all.y) / ui); }
            desk.tick(dt);
            if (desk.pixels != told) { told = desk.pixels; say("PIXELS " + told); }
            Rectangle c = desk.changed(); view.repaint((int) Math.floor(c.x * ui) - 1, (int) Math.floor(c.y * ui) - 1, (int) Math.ceil(c.width * ui) + 3, (int) Math.ceil(c.height * ui) + 3);
            javax.swing.RepaintManager.currentManager(view).paintDirtyRegions(); // now, not whenever
        };
        int hz = gc.getDevice().getDisplayMode().getRefreshRate(); long step = 1_000_000_000L / Math.max(50, Math.min(75, hz <= 1 ? 60 : hz > 75 ? 60 : hz));
        Thread clock = new Thread(() -> { // a steady beat: Swing's own timer stumbles on Windows
            long next = System.nanoTime();
            while (!bye) try { SwingUtilities.invokeAndWait(frameOnce); next = Math.max(next + step, System.nanoTime() + 2_000_000); long rest = Math.max(0, next - System.nanoTime()); Thread.sleep(rest / 1_000_000, (int) (rest % 1_000_000)); } catch (InterruptedException e) { return; } catch (Exception e) { System.err.println("A frame went wrong: " + e.getCause()); e.printStackTrace(); }
        }, "clock");
        clock.setDaemon(true); clock.start();
        say("READY");
        if (test != null) selfTest(test);
    }

    private static String b64(String s) { return java.util.Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    /** Leaves the game the pictures of your icons and where their files are. That stays on this computer. */
    private void files() {
        try {
            File to = new File(dir, "files"); to.mkdirs();
            java.util.Map<String, String> known = new java.util.LinkedHashMap<>();
            File list = new File(to, "files.txt");
            if (list.isFile()) for (String l : Files.readAllLines(list.toPath())) { int c = l.indexOf('\t'); if (c > 0) known.put(l.substring(0, c), l); }
            for (Icon i : desk.icons) {
                String n = Icon.shortName(i.name), key = b64(n); known.put(key, key + "\t" + (i.path == null ? "" : b64(i.path)));
                java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(i.image.getWidth(), i.image.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB); Graphics2D g = im.createGraphics(); g.drawImage(i.image, 0, 0, null); g.dispose();
                javax.imageio.ImageIO.write(im, "png", new File(to, Integer.toHexString(n.hashCode()) + ".png"));
            }
            Files.write(list.toPath(), known.values());
        } catch (Exception e) { System.err.println("Couldn't write down your icons: " + e); }
    }

    /** The same for a program you take along: what its window looked like, seen only by you. */
    private void app(String name, java.awt.image.BufferedImage im) {
        try {
            File to = new File(dir, "files"); to.mkdirs(); File list = new File(to, "files.txt"); String key = b64(name); List<String> all = new ArrayList<>(); if (list.isFile()) all.addAll(Files.readAllLines(list.toPath()));
            all.removeIf(l -> l.startsWith(key + "\t")); all.add(key + "\t"); Files.write(list.toPath(), all);
            java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(256, 256, java.awt.image.BufferedImage.TYPE_INT_ARGB); Graphics2D g = out.createGraphics(); g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setColor(new Color(0x2B2F38)); g.fillRect(0, 0, 256, 256); g.setColor(new Color(0x3E8BFF)); g.fillRect(4, 4, 248, 22); g.setColor(Color.WHITE); for (int i = 0; i < 3; i++) g.fillRect(244 - i * 18 - 10, 10, 10, 10);
            if (im != null) { double k = Math.min(248.0 / im.getWidth(), 224.0 / im.getHeight()); int w = (int) (im.getWidth() * k), h = (int) (im.getHeight() * k); g.drawImage(im, 128 - w / 2, 28 + (224 - h) / 2, w, h, null); }
            g.dispose(); javax.imageio.ImageIO.write(out, "png", new File(to, Integer.toHexString(name.hashCode()) + ".png"));
        } catch (Exception e) { System.err.println("Couldn't write down " + name + ": " + e); }
    }

    private static void say(String s) { System.out.println(s); System.out.flush(); }

    private void play() { if (!desk.playing) { desk.play(true); frame.toFront(); frame.requestFocus(); frame.getContentPane().requestFocusInWindow(); } }
    private long settled;
    private void rest() { if (System.currentTimeMillis() < settled) return; if (desk.playing && !desk.leaving && !desk.paused) { desk.play(false); desk.say("Click me to play again!"); } }

    /** While the game's own window is where the desktop was. Nothing here is put back or let go: you're only next door. */
    private boolean away;
    private void gone() { if (!desk.leaving) return; away = true; frame.setVisible(false); }
    /** In front and with the keyboard; the game's window may take a moment to step aside, so more than once if need be. */
    private void front(int more) {
        if (away || desk.paused || bye) return;
        frame.setAlwaysOnTop(true); frame.toFront(); frame.requestFocus(); frame.getContentPane().requestFocusInWindow();
        if (more <= 0) { settled = 0; if (frame.isFocused()) play(); else rest(); return; }
        settled = System.currentTimeMillis() + 400; // other windows come and go while the game's steps aside
        javax.swing.Timer t = new javax.swing.Timer(150, e -> front(frame.isFocused() && more < 5 ? 0 : more - 1)); t.setRepeats(false); t.start();
    }
    private void back() {
        away = false; desk.comeIn(); last = System.nanoTime(); settled = System.currentTimeMillis() + 1500; frame.setVisible(true); front(8); frame.repaint();
        javax.swing.Timer t = new javax.swing.Timer(180, e -> say("SEEN")); t.setRepeats(false); t.start();
    }

    private void paste() {
        try {
            StickProfile p = StickProfile.parse((String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor));
            if (p != null) { desk.me.look = desk.allowed(p); desk.say("New look!"); Files.writeString(new File(dir, "profile.txt").toPath(), p.code()); } else desk.say("That's not a STICK code");
        } catch (Exception e) { desk.say("That's not a STICK code"); }
    }

    private void leave() {
        if (bye) return;
        bye = true; if (desk.windows != null) desk.windows.letOthersFront();
        desk.apps.releaseAll(); desk.giveIcons();
        desk.save(new File(dir, world));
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
                SwingUtilities.invokeAndWait(() -> { desk.use(9); for (int i = 0; i < 60; i++) desk.pen(140 + i * 5, desk.floor - 200 - Math.sin(i / 9.0) * 40, false); });
                Thread.sleep(1200);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "1-play.png"));
                SwingUtilities.invokeAndWait(() -> { desk.toggleWaves(); desk.rival(desk.w - 200, 2.1); });
                Thread.sleep(3500);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "2-waves.png"));
                // does it ever flicker? a block that stays put has to be there every time
                int gone = 0; Rectangle spot = new Rectangle((int) (all.x + 14 * Desk.B * ui) + 6, (int) (all.y + (desk.floor - Desk.B) * ui) + 6, 24, 24); java.awt.image.BufferedImage first = robot.createScreenCapture(spot);
                for (int i = 0; i < 40; i++) { java.awt.image.BufferedImage now = robot.createScreenCapture(spot); int off = 0; for (int q = 0; q < 24 * 24; q++) if (now.getRGB(q % 24, q / 24) != first.getRGB(q % 24, q / 24)) off++; if (off > 60) gone++; Thread.sleep(23); }
                say("frames where a block was missing: " + gone + " of 40");
                SwingUtilities.invokeAndWait(() -> { desk.toggleWaves(); rest(); });
                if (!desk.panes.isEmpty()) { Desk.Pane p = desk.panes.get(0); SwingUtilities.invokeAndWait(() -> { desk.me.x = p.x() + p.w() / 2; desk.me.y = Math.max(60, p.y() - 30); desk.me.vx = desk.me.vy = 0; }); }
                Thread.sleep(1000);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "3-rest.png"));
                say("icons: " + desk.icons.size());
                for (Icon i : desk.icons) say("  " + i.name + " [" + i.path + "] " + (int) i.x + "," + (int) i.y + " size " + (int) i.size);
                if (!desk.icons.isEmpty()) {
                    Icon i = desk.icons.get(0); double ox = i.x, oy = i.y;
                    SwingUtilities.invokeAndWait(() -> { play(); i.x = 640; i.y = 300; }); Thread.sleep(700);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "4-icon-moving.png"));
                    SwingUtilities.invokeAndWait(this::rest); Thread.sleep(1200);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "5-icon-moved.png"));
                    SwingUtilities.invokeAndWait(() -> { play(); say("Windows now has it at " + (int) i.x + "," + (int) i.y); desk.tidy(); rest(); play(); say("and back at " + (int) i.x + "," + (int) i.y + ", was " + (int) ox + "," + (int) oy); rest(); });
                }
                if (!desk.panes.isEmpty()) { // throw one, break it, mend it
                    Desk.Pane p = desk.panes.get(0);
                    SwingUtilities.invokeAndWait(() -> { play(); desk.me.x = Math.max(20, p.x() - 20); desk.me.y = desk.floor; desk.mouse(p.x() + 30, p.y() + 30); desk.apps.grab(); }); Thread.sleep(900);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "8-carried.png")); say("carrying a window: " + (desk.apps.load != null) + " " + desk.panes.get(0));
                    SwingUtilities.invokeAndWait(() -> { desk.mouse(desk.me.x + 300, desk.me.y - 200); desk.apps.hurl(); }); Thread.sleep(350); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "9-thrown.png")); Thread.sleep(1800);
                    say("after the throw: Windows has it at " + windows.list() + ", we have " + desk.panes + ", " + desk.apps.program(windows.title(p.id())));
                    SwingUtilities.invokeAndWait(() -> { for (Desk.Pane q : desk.panes) if (q.id() == p.id()) { desk.apps.crack(q, q.x() + 80, q.y() + 80, 3, 0); } }); Thread.sleep(300); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "10-cracked.png"));
                    SwingUtilities.invokeAndWait(() -> { for (Desk.Pane q : desk.panes) if (q.id() == p.id()) { desk.apps.crack(q, q.x() + 120, q.y() + 90, 9, 200); } }); Thread.sleep(260); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "11-shattered.png")); Thread.sleep(900);
                    say("shattered: " + windows.list().size() + " windows left, still playing " + desk.playing); SwingUtilities.invokeAndWait(() -> desk.apps.mend()); Thread.sleep(1500);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "12-mended.png")); say("mended: " + windows.list() + ", was " + p + ", still playing " + desk.playing);
                    SwingUtilities.invokeAndWait(() -> desk.gravity()); Thread.sleep(1800); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "13-gravity.png")); SwingUtilities.invokeAndWait(() -> { desk.gravity(); desk.apps.mend(); }); Thread.sleep(700);
                    for (Desk.Pane q : new ArrayList<>(desk.panes)) SwingUtilities.invokeAndWait(() -> desk.apps.crack(q, q.x() + 50, q.y() + 50, 9, 0)); Thread.sleep(600); SwingUtilities.invokeAndWait(this::rest); Thread.sleep(800); say("let go: " + windows.list());
                }
                SwingUtilities.invokeAndWait(() -> { play(); desk.me.x = 250; desk.me.y = desk.floor; desk.me.vx = desk.me.vy = 0; desk.use(1); desk.mouse(272, desk.h - 5); desk.press(1, true); }); Thread.sleep(600); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "14-taskbar.png")); Thread.sleep(900);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "15-hole.png")); SwingUtilities.invokeAndWait(() -> { desk.press(1, false); desk.me.x = desk.col(272) * 32 + 16; }); Thread.sleep(2200);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "16-caves.png")); say("under the taskbar: room " + desk.room());
                { // running about down there: is every frame whole, and do they come evenly?
                    Rectangle bar = new Rectangle(all.x + desk.hudW / 2 - 180, all.y + 12, 360, 36); SwingUtilities.invokeAndWait(() -> desk.mouse(desk.hudW / 2.0 / ui - 300, 20)); SwingUtilities.invokeAndWait(() -> desk.mouse((desk.hudW / 2.0 + 20) / ui, 20)); Thread.sleep(300); java.awt.image.BufferedImage still = robot.createScreenCapture(bar); int torn = 0;
                    SwingUtilities.invokeAndWait(() -> { beats.clear(); desk.toggleCrew(); desk.key(KeyEvent.VK_D, true); });
                    for (int i = 0; i < 60; i++) { if (i == 30) SwingUtilities.invokeAndWait(() -> { desk.key(KeyEvent.VK_D, false); desk.key(KeyEvent.VK_A, true); }); java.awt.image.BufferedImage n = robot.createScreenCapture(bar); int off = 0; for (int q = 0; q < 360 * 36; q++) if (n.getRGB(q % 360, q / 360) != still.getRGB(q % 360, q / 360)) off++; if (off > 6000) torn++; Thread.sleep(21); }
                    List<Long> gaps = new ArrayList<>(); SwingUtilities.invokeAndWait(() -> { desk.key(KeyEvent.VK_A, false); for (int i = 1; i < beats.size(); i++) gaps.add((beats.get(i) - beats.get(i - 1)) / 100_000); }); java.util.Collections.sort(gaps);
                    say("camera moving: " + torn + " of 60 frames broken; ms between frames: half under " + gaps.get(gaps.size() / 2) / 10.0 + ", 95 in 100 under " + gaps.get(gaps.size() * 95 / 100) / 10.0 + ", longest " + gaps.get(gaps.size() - 1) / 10.0);
                    javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "17-run.png"));
                }
                SwingUtilities.invokeAndWait(this::rest); Thread.sleep(300);
                SwingUtilities.invokeAndWait(() -> { play(); desk.turn(""); }); Thread.sleep(300); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "18-menu.png"));
                SwingUtilities.invokeAndWait(() -> desk.turn("controls")); Thread.sleep(300); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "19-controls.png"));
                SwingUtilities.invokeAndWait(() -> { desk.turn(null); desk.clear(); desk.rush(); }); Thread.sleep(900); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "20-coins.png")); SwingUtilities.invokeAndWait(() -> { desk.rush(); rest(); });
                say("windows seen: " + desk.panes.size() + " " + desk.panes);
                say("standing on a window: " + (desk.me.standing != null) + " at " + (int) desk.me.x + "," + (int) desk.me.y);
                SwingUtilities.invokeAndWait(() -> { play(); desk.toggleCrew(); for (int i = 0; i < 5; i++) { desk.me.x = 12; desk.me.y = desk.floor; desk.me.face = -1; desk.strike(desk.me, 0); } });
                Thread.sleep(400); javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "6-broken.png"));
                SwingUtilities.invokeAndWait(() -> { desk.me.x = 11; desk.key(KeyEvent.VK_A, true); }); Thread.sleep(300); SwingUtilities.invokeAndWait(() -> desk.key(KeyEvent.VK_A, false)); Thread.sleep(2500);
                javax.imageio.ImageIO.write(robot.createScreenCapture(all), "png", new File(out, "7-behind.png")); say("room " + desk.room());
                SwingUtilities.invokeAndWait(this::rest); say("room after letting go " + desk.room() + ", one block is " + Desk.B * ui + " px");
                say("scale " + desk.scale + ", floor " + desk.floor + " of " + all.height);
                code = 0;
            } catch (Throwable e) { e.printStackTrace(); }
            System.exit(code);
        }).start();
    }
}
