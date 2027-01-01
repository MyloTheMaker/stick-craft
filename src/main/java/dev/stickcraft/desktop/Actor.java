package dev.stickcraft.desktop;

import dev.stickcraft.rig.StickProfile;
import dev.stickcraft.rig.StickRig;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** A stick figure on the desktop: you, a friend or a rival. Same moves for everyone. */
final class Actor {
    final Desk d;
    StickProfile look;
    final StickRig rig = new StickRig();
    final StickRig.In in = new StickRig.In();
    double x, y, vx, vy, hp = 20, maxHp = 20, size = 1, turn = Math.PI / 2, hurt, dead;
    int face = 1, team;
    String name;
    // what it wants to do; filled in by the keyboard or by think()
    double walk;
    boolean sprint, jump, jumpTap, down, downTap, dashTap;
    double aimX, aimY;
    Tool tool = Tool.FISTS;
    boolean ground, grabbed;
    int jumps, wall; // wall: -1 left, 1 right
    private StickRig.Move move = StickRig.Move.NONE;
    private double moveT, dashWait, attackT = -1, comboWait, coyote, think, useT;
    private int combo = -1;
    private boolean landedHit;
    double shootWait, emoteT, actT;
    int emote = -1;
    Object standing;
    final Deque<int[]> plan = new ArrayDeque<>();
    private double fighting, stuck, planT, goal = Double.NaN;
    private final Random r = new Random();

    enum Tool { FISTS, SWORD, PICK, BOW, PEN, ERASER, BLOCK, STAFF, HAND, ITEM }

    Actor(Desk d, StickProfile look, int team, double x, double y) { this.d = d; this.look = look; this.team = team; this.x = x; this.y = y; rig.update(look, in, 0.001); }

    double half() { return 9 * size; }
    double tall() { return (move == StickRig.Move.SLIDE ? 24 : 54) * size; }
    double eye() { return y - 46 * size; }

    void attack() {
        if (attackT >= 0 && attackT < 0.62 || dead > 0) return;
        combo = comboWait > 0 ? (combo + 1) % 4 : 0;
        attackT = 0; comboWait = 0.75; landedHit = false; emote = -1;
        if (combo == 3) vy = Math.min(vy, -190); else if (ground) vx += face * 70;
        Synth.play("entity/player/attack/sweep1", tool == Tool.SWORD ? 1.1 : 1.5, 0.35);
    }

    void hit(double damage, double kx, double ky, Actor by) {
        if (dead > 0 || hurt > 0.55) return;
        hp -= damage; hurt = 1; vx += kx / size; vy += ky / size; emote = -1; plan.clear();
        if (d.set.numbers) d.text(x, y - 60 * size, String.valueOf((int) Math.ceil(damage)), team == 1 ? 0xFFE08A : 0xFF7A6B);
        d.burst(x, y - 32 * size, 6, look.color, 120);
        Synth.play("damage/hit1", 1, 0.7);
        if (hp <= 0) { dead = 0.001; d.died(this); }
    }

    void tick(double dt) {
        if (dead > 0) { dead += dt; hurt = 0; }
        hurt = Math.max(0, hurt - dt * 2.6);
        comboWait -= dt; dashWait -= dt; shootWait -= dt; actT -= dt;
        if (this != d.me || !d.playing) think(dt);
        if (emote >= 0) { emoteT += dt; if (Math.abs(walk) > 0.1 || jumpTap || !ground && emote != 6 || (emote == 6 && emoteT > 0.7)) emote = -1; }
        if (!grabbed) physics(dt);
        if (attackT >= 0) {
            attackT += dt * (combo == 3 ? 2.6 : 3.3);
            if (!landedHit && attackT > 0.18) { landedHit = true; d.strike(this, combo); }
            if (attackT >= 1) attackT = -1;
        }
        jumpTap = downTap = dashTap = false;
        animate(dt);
    }

    private void physics(double dt) {
        boolean alive = dead == 0;
        moveT += dt;
        if (move == StickRig.Move.FLIP && moveT > 0.5 || move == StickRig.Move.SLIDE && (moveT > 0.55 || !ground) || move == StickRig.Move.DASH && moveT > 0.22) set(StickRig.Move.NONE);
        boolean ladder = d.climb(x, y - 20) && alive;
        double grip = d.swinging(this) ? 0.35 : 5;
        double want = alive && move != StickRig.Move.SLIDE && move != StickRig.Move.DASH ? walk * (sprint ? 255 : 130) * (down && ground ? 0.4 : 1) : vx;
        vx += (want - vx) * (1 - Math.exp(-dt * (ground ? (d.slick(this) ? 2 : 14) : grip)));
        if (move == StickRig.Move.SLIDE) vx *= Math.exp(-dt * 1.6);
        if (Math.abs(walk) > 0.1 && attackT < 0) face = walk > 0 ? 1 : -1;

        if (alive) {
            if (dashTap && dashWait <= 0) { dashWait = 0.7; set(StickRig.Move.DASH); vx = face * 620; vy = -30; d.burst(x, y - 28, 8, look.item, 90); Synth.play("entity/player/attack/sweep1", 1.8, 0.15); }
            if (downTap && !ground && !ladder && move != StickRig.Move.POUND) { set(StickRig.Move.POUND); vy = 760; vx *= 0.2; }
            else if (downTap && ground && Math.abs(vx) > 170) { set(StickRig.Move.SLIDE); vx = face * 430; }
            coyote = ground ? 0.09 : coyote - dt;
            if (jumpTap) {
                if (coyote > 0 || ladder) { vy = -430; coyote = 0; jumps = 1; ground = false; set(StickRig.Move.NONE); Synth.play("entity/player/attack/sweep1", 1.8, 0.15); }
                else if (wall != 0) { vy = -420; vx = -wall * (this == d.me && d.playing ? 300 : 110); face = -wall; jumps = 1; set(StickRig.Move.FLIP); d.burst(x + wall * 9, y - 20, 5, 0xDDDDDD, 60); Synth.play("entity/player/attack/sweep1", 1.8, 0.15); }
                else if (jumps > 0) { jumps--; vy = -400; set(StickRig.Move.FLIP); d.burst(x, y, 8, look.item, 70); Synth.play("entity/player/attack/sweep1", 1.8, 0.15); }
            }
        }
        if (ladder && move != StickRig.Move.POUND) vy = jump ? -150 : down ? 150 : Math.min(vy, 20);
        else if (move != StickRig.Move.DASH) vy += (vy < 0 && !jump && attackT < 0 && this == d.me ? 1900 : 1150) * dt;
        boolean sliding = wall != 0 && !ground && vy > 60 && walk * wall > 0.3 && alive;
        if (sliding) { vy = 60; if (move == StickRig.Move.NONE) set(StickRig.Move.CLING); } else if (move == StickRig.Move.CLING) set(StickRig.Move.NONE);
        gliding = this == d.me && d.playing && d.elytra && jump && !ground && vy > 30 && !ladder && alive;
        if (gliding) { vy += (75 - vy) * (1 - Math.exp(-dt * 9)); vx += (face * 430 - vx) * (1 - Math.exp(-dt * 3)); }
        vy = Math.min(vy, 1100);

        boolean was = ground;
        double fall = vy;
        d.move(this, dt);
        if (ground) {
            jumps = 1;
            if (!was && fall > 200) d.burst(x, y, 4, 0xCCCCCC, 40);
            if (move == StickRig.Move.POUND) { set(StickRig.Move.NONE); d.slam(this); }
            if (move == StickRig.Move.CLING || move == StickRig.Move.FLIP) set(StickRig.Move.NONE);
        }
        if (Math.abs(vx) > 200 && r.nextDouble() < dt * 30 && look.trail > 0) d.trail(this);
    }

    private void set(StickRig.Move m) { move = m; moveT = 0; }

    private void animate(double dt) {
        double side = face * (Math.abs(vx) < 20 && attackT < 0 && !pointing && ground ? 1.05 : 1.35);
        turn += (side - turn) * (1 - Math.exp(-dt * 16));
        double b = Desk.B * size;
        in.time = d.time + name().hashCode() % 100;
        in.forward = vx * face / b; in.side = 0; in.vy = -vy / b; in.ground = ground && !grabbed;
        in.crouch = down && ground && move == StickRig.Move.NONE;
        in.move = d.wet(x, y - 30) && !ground ? StickRig.Move.SWIM : d.climb(x, y - 20) && !ground ? StickRig.Move.CLIMB : gliding ? StickRig.Move.DASH : move; in.moveTime = moveT;
        in.attack = attackT >= 0 ? combo : -1; in.attackT = Math.max(0, attackT);
        in.weapon = tool == Tool.SWORD || tool == Tool.PICK || tool == Tool.STAFF;
        in.holdRight = tool != Tool.FISTS && tool != Tool.HAND;
        double ax = (aimX - x) * face, ay = aimY - eye();
        boolean aiming = this == d.me && d.playing || d.time - aimed < 0.6;
        in.headPitch = aiming ? Math.max(-1.3, Math.min(1.3, Math.atan2(ay, Math.max(12, Math.abs(ax))))) : 0;
        in.headYaw = 0;
        useT = pointing ? Math.min(1, useT + dt * 5) : 0;
        in.useT = useT;
        in.use = !pointing ? StickRig.Use.NONE : tool == Tool.BOW ? StickRig.Use.BOW : StickRig.Use.POINT;
        if (pointing && tool == Tool.PICK) { in.attack = 2; in.attackT = d.time * 3.2 % 1; in.use = StickRig.Use.NONE; }
        in.loose = grabbed; in.floor = (lx, lz) -> (y - d.groundNear(x + face * lz * b, y, 28 * size)) / b;
        if (grabbed) { in.forward = vx * face / b * 0.4; in.vy = -vy / b * 0.4; }
        if (attackT >= 0 || hurt > 0) fighting = 3; else fighting -= dt;
        in.fight = fighting > 0 && tool != Tool.PEN && tool != Tool.ERASER && tool != Tool.BLOCK && tool != Tool.HAND; in.tired = hp < maxHp * 0.3;
        if (in.fight && look.trail == 5 && r.nextDouble() < dt * 40) d.flame(this);
        eating -= dt; if (eating > 0) in.use = StickRig.Use.EAT;
        if (this == d.me && d.apps.load != null) { in.use = StickRig.Use.CARRY; in.holdRight = false; }
        in.emote = emote; in.emoteT = emoteT; in.hurt = hurt; in.dead = Math.min(1, dead * 2);
        rig.update(look, in, dt);
    }

    /** Busy pointing at aimX, aimY (drawing, digging, pulling a bow). */
    boolean pointing;
    /** More than 0: chewing. */
    double eating;
    private boolean gliding;
    private double aimed = -9;
    private String name() { return name == null ? "stick" : name; }

    /** What everybody does who isn't being played. */
    private void think(double dt) {
        pointing = false;
        if (dead > 0 || grabbed) { walk = 0; return; }
        jump = vy < 0; down = false;
        Object[] found = d.nearestFoe(this);
        if (found != null) {
            double tx = (Double) found[0], ty = (Double) found[1], dx = tx - x, far = Math.abs(dx);
            plan.clear(); goal = Double.NaN; emote = -1;
            aimX = tx; aimY = ty - 25; aimed = d.time;
            boolean shooter = tool == Tool.BOW || tool == Tool.STAFF;
            sprint = far > 90;
            walk = shooter && far < 260 ? (far < 130 ? -Math.signum(dx) : 0) : far > 30 * size ? Math.signum(dx) : 0;
            if (walk == 0 && attackT < 0) face = dx > 0 ? 1 : -1;
            if (shooter && far < 520 && shootWait <= 0) {
                shootWait = tool == Tool.STAFF ? 1.1 : 1.3; face = dx > 0 ? 1 : -1;
                if (tool == Tool.STAFF) d.throwBlock(this, tx, ty - 25); else d.shoot(this, tx, ty - 30);
            }
            if (!shooter && far < 46 * size + 12 && Math.abs(ty - y) < 70 * size && actT <= 0) { attack(); actT = team == 1 ? 0.55 + r.nextDouble() * 0.5 : 0.3; }
            if (ground && (wall != 0 || ty < y - 50 && far < 160) && r.nextDouble() < dt * 5) jumpTap = jump = true;
            if (!ground && jumps > 0 && vy > 40 && ty < y - 30 && r.nextDouble() < dt * 6) jumpTap = true;
            if (!ground && wall != 0 && vy > -40 && ty < y + 20 && r.nextDouble() < dt * 7) jumpTap = jump = true;
            stuck = wall != 0 && walk * wall > 0 ? stuck + dt : 0;
            if (stuck > 0.9) { stuck = 0.6; for (int i = 1; i >= 0 && !d.world(); i--) if (d.dig(d.col(x + wall * (half() + 8)), d.row(y - 12 - i * 32), true) != null) break; attack(); }
            if (far > 150 && far < 320 && r.nextDouble() < dt * 0.6) dashTap = true;
            return;
        }
        if (hp < maxHp) hp = Math.min(maxHp, hp + dt * 0.7);
        if (!plan.isEmpty()) { // building something
            int[] p = plan.peek();
            double tx = p[0] * Desk.B + Desk.B / 2.0;
            aimX = tx; aimY = p[1] * Desk.B + Desk.B / 2.0; aimed = d.time;
            sprint = false;
            walk = Math.abs(tx - x) > 110 ? Math.signum(tx - x) : 0;
            if (wall != 0 && ground && walk != 0) jumpTap = jump = true;
            planT -= dt;
            if (walk == 0) { pointing = true; face = tx > x ? 1 : -1; }
            if (planT <= 0 && (walk == 0 || planT < -3)) { planT = 0.14; d.place(p[0], p[1], Tile.ALL[p[2]], this); plan.poll(); }
            if (plan.isEmpty()) think = 3;
            return;
        }
        think -= dt;
        if (this != d.me && d.me != null && Math.abs(d.me.x - x) > 420 && d.playing) goal = d.me.x + r.nextInt(160) - 80;
        if (!Double.isNaN(goal)) {
            walk = Math.signum(goal - x);
            if (Math.abs(goal - x) < 12) { goal = Double.NaN; walk = 0; think = 1 + r.nextDouble() * 2; }
            if (ground && wall != 0 && r.nextDouble() < dt * 6) jumpTap = jump = true;
            if (!ground && wall != 0 && vy > 0 && r.nextDouble() < dt * 5) jumpTap = jump = true;
            if (ground && r.nextDouble() < dt * 0.06) jumpTap = jump = true;
            if (!ground && vy > 0 && vy < 90 && r.nextDouble() < dt * 2) jumpTap = true;
            return;
        }
        walk = 0;
        double mx = d.mouseX - x;
        if (Math.abs(mx) < 170 && Math.abs(d.mouseY - eye()) < 170) { face = mx > 0 ? 1 : -1; aimX = d.mouseX; aimY = d.mouseY; aimed = d.time; }
        if (think > 0) return;
        int pick = r.nextInt(12);
        if (pick < 5) { goal = 40 + r.nextDouble() * (d.w - 80); sprint = r.nextInt(3) == 0; }
        else if (pick < 9) { emote = new int[]{-1, -1, -1, 2, 2, 0}[r.nextInt(6)]; emoteT = 0; think = 5 + r.nextDouble() * 8; }
        else if (pick == 9 && this != d.me) d.planSomething(this);
        else if (d.platformNear(this) instanceof Double to) { goal = to; sprint = true; }
        think = Math.max(think, 2 + r.nextDouble() * 4);
    }
}
