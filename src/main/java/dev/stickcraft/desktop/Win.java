package dev.stickcraft.desktop;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;

import java.util.ArrayList;
import java.util.List;

/**
 * The windows that are open right now, from Windows itself. It only reads where they are; push() moves one a little and is only used
 * with "Mischief" on. Loaded by name from Desk, so everything works without it.
 */
public final class Win implements Desk.Windows {
    @Structure.FieldOrder({"left", "top", "right", "bottom"})
    public static class RECT extends Structure { public int left, top, right, bottom; }

    public interface Proc extends StdCallLibrary.StdCallCallback { boolean callback(Pointer hwnd, Pointer data); }

    public interface User32 extends StdCallLibrary {
        boolean EnumWindows(Proc proc, Pointer data);
        boolean IsWindowVisible(Pointer hwnd);
        boolean IsIconic(Pointer hwnd);
        boolean IsZoomed(Pointer hwnd);
        boolean GetWindowRect(Pointer hwnd, RECT r);
        int GetWindowThreadProcessId(Pointer hwnd, IntByReference pid);
        int GetClassNameW(Pointer hwnd, char[] name, int max);
        int GetWindowTextLengthW(Pointer hwnd);
        int GetWindowTextW(Pointer hwnd, char[] out, int max);
        boolean PrintWindow(Pointer hwnd, Pointer dc, int how);
        boolean IsHungAppWindow(Pointer hwnd);
        boolean AllowSetForegroundWindow(int process);
        Pointer FindWindowExW(Pointer parent, Pointer after, char[] cls, char[] title);
        boolean ClientToScreen(Pointer hwnd, Pointer point);
        boolean ScreenToClient(Pointer hwnd, Pointer point);
        boolean ShowWindow(Pointer hwnd, int how);
        Pointer GetDC(Pointer hwnd);
        int ReleaseDC(Pointer hwnd, Pointer dc);
        boolean SetWindowPos(Pointer hwnd, Pointer after, int x, int y, int w, int h, int flags);
    }

    public interface Dwm extends Library { int DwmGetWindowAttribute(Pointer hwnd, int what, Pointer out, int size); }

    public interface Gdi extends StdCallLibrary {
        int GetObjectW(Pointer o, int size, Pointer out);
        int GetDIBits(Pointer dc, Pointer bitmap, int start, int lines, int[] bits, Pointer info, int use);
        boolean DeleteObject(Pointer o);
        Pointer CreateCompatibleDC(Pointer dc);
        Pointer CreateCompatibleBitmap(Pointer dc, int w, int h);
        Pointer SelectObject(Pointer dc, Pointer o);
        boolean DeleteDC(Pointer dc);
    }
    public interface Ole extends StdCallLibrary {
        int CoInitializeEx(Pointer r, int how);
        int CoCreateInstance(Pointer cls, Pointer outer, int where, Pointer iid, Pointer[] out);
        void CoTaskMemFree(Pointer p);
        int IIDFromString(char[] s, Pointer out);
    }

    private final Gdi gdi = Native.load("gdi32", Gdi.class);
    private final Ole ole = Native.load("ole32", Ole.class);
    private final User32 user = Native.load("user32", User32.class);
    private final Dwm dwm = Native.load("dwmapi", Dwm.class);
    private final long me = ProcessHandle.current().pid();

    /** In screen pixels, the one in front first. */
    @Override public List<Desk.Pane> list() {
        List<Desk.Pane> out = new ArrayList<>();
        Proc proc = (w, d) -> {
            if (!user.IsWindowVisible(w) || user.IsIconic(w) || user.GetWindowTextLengthW(w) == 0) return true;
            IntByReference pid = new IntByReference();
            user.GetWindowThreadProcessId(w, pid);
            if (pid.getValue() == me) return true;
            char[] name = new char[64];
            String cls = new String(name, 0, user.GetClassNameW(w, name, 64));
            if (cls.equals("Progman") || cls.equals("WorkerW") || cls.startsWith("Shell_") || cls.equals("Windows.UI.Core.CoreWindow")) return true;
            try (com.sun.jna.Memory hidden = new com.sun.jna.Memory(4)) {
                hidden.setInt(0, 0);
                if (dwm.DwmGetWindowAttribute(w, 14, hidden, 4) == 0 && hidden.getInt(0) != 0) return true;
            }
            RECT r = new RECT();
            r.write();
            if (dwm.DwmGetWindowAttribute(w, 9, r.getPointer(), 16) == 0) r.read();
            else if (!user.GetWindowRect(w, r)) return true;
            if (r.right - r.left < 60 || r.bottom - r.top < 30) return true;
            out.add(new Desk.Pane(Pointer.nativeValue(w), r.left, r.top, r.right - r.left, r.bottom - r.top, user.IsZoomed(w)));
            return true;
        };
        user.EnumWindows(proc, null);
        return out;
    }

    @Override public void push(long id, int dx, int dy) {
        Pointer w = new Pointer(id);
        RECT r = new RECT();
        if (user.IsZoomed(w) || !user.GetWindowRect(w, r)) return;
        user.SetWindowPos(w, null, r.left + dx, r.top + dy, 0, 0, 0x0001 | 0x0004 | 0x0010 | 0x4000); // no resize, no reorder, no focus, don't wait
    }

    @Override public void minimize(long id) { user.ShowWindow(new Pointer(id), 7); } // without waking up another window
    @Override public void restore(long id, boolean max) { user.ShowWindow(new Pointer(id), max ? 3 : 4); }
    @Override public void letOthersFront() { user.AllowSetForegroundWindow(-1); }
    @Override public String title(long id) { char[] c = new char[256]; return new String(c, 0, user.GetWindowTextW(new Pointer(id), c, 256)); }

    /** What you see of it, without the see-through border that Windows puts around. */
    private RECT seen(Pointer w) { RECT r = new RECT(); r.write(); if (dwm.DwmGetWindowAttribute(w, 9, r.getPointer(), 16) == 0) r.read(); else user.GetWindowRect(w, r); return r; }
    @Override public void place(long id, int x, int y) {
        Pointer w = new Pointer(id); RECT r = new RECT();
        if (user.IsIconic(w) || user.IsZoomed(w) || !user.GetWindowRect(w, r)) return;
        RECT s = seen(w); user.SetWindowPos(w, null, x + r.left - s.left, y + r.top - s.top, 0, 0, 0x0001 | 0x0004 | 0x0010 | 0x4000);
    }
    @Override public java.awt.image.BufferedImage picture(long id) {
        Pointer w = new Pointer(id); RECT r = new RECT();
        if (user.IsHungAppWindow(w) || user.IsIconic(w) || !user.GetWindowRect(w, r)) return null;
        RECT s = seen(w); int ww = r.right - r.left, hh = r.bottom - r.top, sw = s.right - s.left, sh = s.bottom - s.top;
        if (ww < 8 || hh < 8 || ww > 8000 || hh > 8000 || sw < 8 || sh < 8) return null;
        Pointer screen = user.GetDC(null), dc = gdi.CreateCompatibleDC(screen), bmp = gdi.CreateCompatibleBitmap(screen, ww, hh), old = gdi.SelectObject(dc, bmp);
        try (com.sun.jna.Memory info = new com.sun.jna.Memory(64)) {
            if (!user.PrintWindow(w, dc, 2)) return null;
            gdi.SelectObject(dc, old); info.clear(); info.setInt(0, 40); info.setInt(4, ww); info.setInt(8, -hh); info.setShort(12, (short) 1); info.setShort(14, (short) 32);
            int[] bits = new int[ww * hh]; if (gdi.GetDIBits(dc, bmp, 0, hh, bits, info, 0) == 0) return null;
            for (int i = 0; i < bits.length; i++) bits[i] |= 0xFF000000;
            java.awt.image.BufferedImage full = new java.awt.image.BufferedImage(ww, hh, java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE); full.getRaster().setDataElements(0, 0, ww, hh, bits);
            int ox = Math.max(0, s.left - r.left), oy = Math.max(0, s.top - r.top); return full.getSubimage(ox, oy, Math.min(sw, ww - ox), Math.min(sh, hh - oy));
        } finally { gdi.DeleteObject(bmp); gdi.DeleteDC(dc); user.ReleaseDC(null, screen); }
    }

    // ---- desktop icons, asked of Explorer itself through the interfaces it has for that (IFolderView2)

    private static int call(Pointer o, int method, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = o; System.arraycopy(args, 0, all, 1, args.length);
        return com.sun.jna.Function.getFunction(o.getPointer(0).getPointer((long) method * Native.POINTER_SIZE)).invokeInt(all);
    }
    private static void free(Pointer o) { if (o != null) call(o, 2); }
    private com.sun.jna.Memory id(String s) { com.sun.jna.Memory m = new com.sun.jna.Memory(16); ole.IIDFromString((s + "\0").toCharArray(), m); return m; }
    private static Pointer ok(int result, Pointer[] out, String what) { if (result < 0 || out[0] == null) throw new IllegalStateException(what + " 0x" + Integer.toHexString(result)); return out[0]; }
    private static final int ICON = 0x80;

    private Pointer list;
    private Pointer listWindow() {
        if (list != null) return list;
        Pointer top = user.FindWindowExW(null, null, "Progman\0".toCharArray(), null), view = top == null ? null : user.FindWindowExW(top, null, "SHELLDLL_DefView\0".toCharArray(), null);
        for (Pointer w = null; view == null && (w = user.FindWindowExW(null, w, "WorkerW\0".toCharArray(), null)) != null; ) view = user.FindWindowExW(w, null, "SHELLDLL_DefView\0".toCharArray(), null);
        return list = view == null ? null : user.FindWindowExW(view, null, "SysListView32\0".toCharArray(), null);
    }

    /** IFolderView2 of the desktop. To be freed. */
    private Pointer folder() {
        ole.CoInitializeEx(null, 2);
        Pointer[] o = new Pointer[1];
        Pointer shell = ok(ole.CoCreateInstance(id("{9BA05972-F6A8-11CF-A442-00A0C90A8F39}"), null, 0x17, id("{85CB6900-4D95-11CF-960C-0080C7F4EE85}"), o), o, "ShellWindows");
        com.sun.jna.Memory where = new com.sun.jna.Memory(24), none = new com.sun.jna.Memory(24), hwnd = new com.sun.jna.Memory(8);
        where.clear(); none.clear(); where.setShort(0, (short) 3);
        o[0] = null;
        Pointer disp = ok(call(shell, 15, where, none, 8, hwnd, 1, o), o, "the desktop");
        o[0] = null; Pointer services = ok(call(disp, 0, id("{6D5140C1-7436-11CE-8034-00AA006009FA}"), o), o, "services");
        o[0] = null; Pointer browser = ok(call(services, 3, id("{4C96BE40-915C-11CF-99D3-00AA004AE837}"), id("{000214E2-0000-0000-C000-000000000046}"), o), o, "browser");
        o[0] = null; Pointer view = ok(call(browser, 15, (Object) o), o, "view");
        o[0] = null; Pointer folder = ok(call(view, 0, id("{1AF3A467-214F-4298-908E-06B03E0B39F9}"), o), o, "folder view");
        free(view); free(browser); free(services); free(disp); free(shell);
        return folder;
    }

    private final java.util.Map<String, java.awt.image.BufferedImage> pictures = new java.util.HashMap<>();
    /** Before we touched it. */
    private Boolean arranged;

    private int iconSize(Pointer f) { IntByReference mode = new IntByReference(), size = new IntByReference(); return call(f, 36, mode, size) >= 0 && size.getValue() >= 16 && size.getValue() <= 256 ? size.getValue() : 48; }

    @Override public List<Icon> icons() {
        List<Icon> out = new ArrayList<>();
        Pointer lv = listWindow();
        if (lv == null || !user.IsWindowVisible(lv)) return out; // you have them switched off
        Pointer f = folder();
        try {
            if (arranged == null) arranged = call(f, 14) == 0;
            int size = iconSize(f);
            IntByReference n = new IntByReference();
            call(f, 7, 2, n);
            for (int i = 0; i < n.getValue() && i < 400; i++) {
                Pointer[] pidl = new Pointer[1], item = new Pointer[1], text = new Pointer[1];
                if (call(f, 6, i, pidl) < 0 || pidl[0] == null) continue;
                com.sun.jna.Memory at = new com.sun.jna.Memory(8);
                boolean there = call(f, 11, pidl[0], at) >= 0;
                ole.CoTaskMemFree(pidl[0]);
                if (!there || call(f, 29, i, id("{43826D1E-E718-42EE-BC55-A1E261C37BFE}"), item) < 0 || item[0] == null) continue;
                String name = "?";
                if (call(item[0], 5, 0, text) >= 0 && text[0] != null) { name = text[0].getWideString(0); ole.CoTaskMemFree(text[0]); }
                String key = name; for (int k = 2; has(out, key); k++) key = name + " (" + k + ")";
                java.awt.image.BufferedImage im = pictures.get(key + size);
                if (im == null) pictures.put(key + size, im = picture(item[0], size));
                String path = null; Pointer[] where = new Pointer[1];
                if (call(item[0], 5, 0x80058000, where) >= 0 && where[0] != null) { path = where[0].getWideString(0); ole.CoTaskMemFree(where[0]); }
                free(item[0]);
                user.ClientToScreen(lv, at);
                Icon icon = new Icon(key, im, size, at.getInt(0) + size / 2.0, at.getInt(4) + size / 2.0); icon.path = path; out.add(icon);
            }
        } finally { free(f); }
        return out;
    }
    private static boolean has(List<Icon> l, String name) { for (Icon i : l) if (i.name.equals(name)) return true; return false; }

    private java.awt.image.BufferedImage picture(Pointer item, int size) {
        Pointer[] o = new Pointer[1], bmp = new Pointer[1];
        java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
        if (call(item, 0, id("{BCC18B79-BA16-442F-80C4-8A59C30C463B}"), o) < 0 || o[0] == null) return blank(im);
        int got = call(o[0], 3, (long) size << 32 | size, 0, bmp);
        free(o[0]);
        if (got < 0 || bmp[0] == null) return blank(im);
        com.sun.jna.Memory b = new com.sun.jna.Memory(32), info = new com.sun.jna.Memory(64);
        b.clear(); info.clear(); gdi.GetObjectW(bmp[0], 32, b);
        int w = b.getInt(4), h = b.getInt(8);
        if (w <= 0 || h <= 0 || w > 1024 || h > 1024) { gdi.DeleteObject(bmp[0]); return blank(im); }
        info.setInt(0, 40); info.setInt(4, w); info.setInt(8, -h); info.setShort(12, (short) 1); info.setShort(14, (short) 32);
        int[] bits = new int[w * h];
        Pointer dc = user.GetDC(null); gdi.GetDIBits(dc, bmp[0], 0, h, bits, info, 0); user.ReleaseDC(null, dc); gdi.DeleteObject(bmp[0]);
        boolean any = false; for (int v : bits) any |= v >>> 24 != 0;
        if (!any) for (int i = 0; i < bits.length; i++) bits[i] |= 0xFF000000;
        java.awt.image.BufferedImage full = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
        full.getRaster().setDataElements(0, 0, w, h, bits);
        java.awt.Graphics2D g = im.createGraphics();
        double k = Math.min(size / (double) w, size / (double) h);
        g.drawImage(full, (int) ((size - w * k) / 2), (int) ((size - h * k) / 2), (int) (w * k), (int) (h * k), null); g.dispose();
        return im;
    }
    private static java.awt.image.BufferedImage blank(java.awt.image.BufferedImage im) { java.awt.Graphics2D g = im.createGraphics(); g.setColor(java.awt.Color.WHITE); g.fillRoundRect(6, 2, im.getWidth() - 12, im.getHeight() - 4, 6, 6); g.dispose(); return im; }

    @Override public void moveIcon(String name, double x, double y) {
        Pointer lv = listWindow();
        if (lv == null) return;
        Pointer f = null;
        try {
            f = folder();
            if (call(f, 14) == 0) call(f, 24, 1, 0); // "Auto arrange icons" would put it straight back
            int size = iconSize(f);
            IntByReference n = new IntByReference(); call(f, 7, 2, n);
            List<String> seen = new ArrayList<>();
            for (int i = 0; i < n.getValue(); i++) {
                Pointer[] item = new Pointer[1], text = new Pointer[1], pidl = new Pointer[1];
                if (call(f, 29, i, id("{43826D1E-E718-42EE-BC55-A1E261C37BFE}"), item) < 0 || item[0] == null) continue;
                String s = "?"; if (call(item[0], 5, 0, text) >= 0 && text[0] != null) { s = text[0].getWideString(0); ole.CoTaskMemFree(text[0]); }
                free(item[0]);
                String key = s; for (int k = 2; seen.contains(key); k++) key = s + " (" + k + ")";
                seen.add(key);
                if (!key.equals(name) || call(f, 6, i, pidl) < 0) continue;
                com.sun.jna.Memory at = new com.sun.jna.Memory(8), one = new com.sun.jna.Memory(8);
                at.setInt(0, (int) Math.round(x - size / 2.0)); at.setInt(4, (int) Math.round(y - size / 2.0)); user.ScreenToClient(lv, at);
                one.setPointer(0, pidl[0]);
                call(f, 16, 1, one, at, ICON);
                ole.CoTaskMemFree(pidl[0]);
                return;
            }
        } catch (RuntimeException | Error e) { System.err.println("Couldn't move " + name + ": " + e); } finally { free(f); }
    }

    @Override public int iconSize() { Pointer f = null; try { f = folder(); return iconSize(f); } catch (RuntimeException | Error e) { return 0; } finally { free(f); } }

    @Override public void hideIcons(boolean hide) { Pointer lv = listWindow(); if (lv != null) user.ShowWindow(lv, hide ? 0 : 8); }
}
