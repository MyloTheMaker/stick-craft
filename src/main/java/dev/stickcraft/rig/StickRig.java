package dev.stickcraft.rig;

/**
 * Works out where every joint is from what the figure is doing. There are no stored animations: feet follow the distance covered,
 * hands and hips hang on springs, and knees and elbows are solved from where the feet and hands have to be.
 * Plain Java, so the game and the desktop program both use it.
 */
public final class StickRig {
    public enum Move { NONE, FLIP, WALL_LEFT, WALL_RIGHT, SLIDE, DASH, POUND, CLING, RIDE, SWIM, CLIMB, SLEEP, CRAWL, ROLL }
    public enum Use { NONE, BOW, EAT, BLOCK, POINT, RAISE, CARRY }
    public static final String[] EMOTES = {"Wave", "Dance", "Sit", "Laugh", "Point", "Cheer", "Backflip", "Lie down", "Clap", "Flex", "Shrug", "Spin", "Dab", "Floss", "Salute", "Facepalm", "Push-ups", "Meditate", "T-pose", "Headbang"};

    /** Ways to fly with a staff. */
    public static final int FLOAT = 1, RIDE = 2, SURF = 3, CHARGE = 4, ROTOR = 5;
    public interface Floor { double at(double x, double z); }

    /** What the figure is doing. Speeds in blocks a second, in body space; angles in radians. */
    public static final class In {
        public double forward, side, vy, headYaw, headPitch;
        public boolean ground = true, crouch, weapon, holdRight, holdLeft, leftHanded;
        public Move move = Move.NONE;
        public double moveTime;
        /** Which hit of the combo (0 to 3), or -1, and how far along it is (0 to 1). */
        public int attack = -1;
        public double attackT;
        public Use use = Use.NONE;
        public double useT;
        public int emote = -1;
        public double emoteT, hurt, dead, time;
        /** How high the ground is at a spot next to the figure (left, forwards), measured from its feet. Null: flat. */
        public Floor floor;
        /** Being held or thrown: hangs loose. */
        public boolean loose;
        /** In a fight: low, wide and ready. */
        public boolean fight;
        /** Almost out of health: catching its breath when it stands still. */
        public boolean tired;
        /** Flying with a staff, and how: FLOAT and so on, or 0. */
        public int fly;
    }

    /** Somebody else's idea of where things go: hands measured from the shoulders, feet from the hips of an ordinary player. left, grip, aim: which way that is, the back of what's in the hand, and where the whole arm points. */
    public static final class Pose { public V3 hip, neck, up, face, left; public final V3[] hand = new V3[2], foot = new V3[2], grip = new V3[2], aim = new V3[2]; public boolean legs, /** only the arms, and only if it lasts */ soft; /** If they say exactly how things are held: which way its left, up and front are. */ public V3[][] tool; /** What of it counts: the back and head, and each arm. */ public boolean body = true; public final boolean[] arm = {true, true}; }
    /** Followed as far as `follow` says (0 to 1). */
    public Pose other; public double follow;

    public V3 hip = V3.ZERO, chest = V3.ZERO, neck = V3.ZERO, head = V3.ZERO;
    public final V3[] shoulder = new V3[2], elbow = new V3[2], hand = new V3[2], knee = new V3[2], foot = new V3[2];
    /** Hangs from the neck. */
    public final V3[] cloth = new V3[7];
    /** Which way the head points and where its top is. */
    public V3 face = new V3(0, 0, 1), up = new V3(0, 1, 0);

    /** Flying: which way the staff points and where it's held, and how much of that counts (0: it's simply in the hand). */
    public V3 staff = new V3(0, 1, 0), staffAt = V3.ZERO, staffFront = new V3(0, 0, 1); public double staffed;
    private double flying, turned;
    private double phase, lean, leanV, sway, swayV, hipY = 0.9, hipV, lastF, lastS, lastVy, bodyPitch, bodyRoll, spin, whirl;
    private final V3[] h = {null, null}, hv = {V3.ZERO, V3.ZERO}, f = {null, null};
    private boolean wasGround = true;
    /** Fastest it has fallen, seconds in the air and standing about, and how far into a landing roll. */
    private double guard, winded;
    /** How round the legs are, for curve(): bowed in a battle stance. */
    public double legRound = 0.3;
    private double fell, air, idle, rollT = -1;

    private static double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
    private static double mix(double a, double b, double t) { return a + (b - a) * t; }
    private static double ease(double t) { t = clamp(t, 0, 1); return t * t * (3 - 2 * t); }
    private static double hit(double t) { return t < 0.35 ? ease(t / 0.35) : 1 - ease((t - 0.35) / 0.65); }

    public void update(StickProfile p, In in, double dt) {
        dt = clamp(dt, 0, 0.1);
        int n = Math.max(1, (int) Math.ceil(dt * 120));
        for (int i = 0; i < n; i++) step(p, in, dt / n);
        finish(p, in);
        if (other != null && follow > 0.001) take(p, other, Math.min(1, follow));
        if (dt > 0) rag(p, in, dt);
    }

    private void take(StickProfile p, Pose o, double w) {
        double leg = 0.51 * p.legs / 100, arm = 0.34 * p.arms / 100, torso = 0.49 * p.torso / 100;
        V3 spine = o.neck.sub(o.hip).norm(), fwd = o.left.cross(spine).norm(), side = spine.cross(fwd), was = neck;
        V3 at = o.legs ? new V3(o.hip.x, o.hip.y * leg * 1.94 / 0.703, o.hip.z) : hip;
        V3 n = at.add(spine.mul(torso)), lk = o.face.sub(o.up.mul(o.face.dot(o.up))).norm();
        if (o.body) { hip = hip.lerp(at, w); neck = neck.lerp(n, w); up = up.lerp(o.up, w).norm(); face = face.lerp(lk, w).norm(); head = neck.add(up.mul(p.headUp())); chest = hip.lerp(neck, 0.55); }
        else { spine = neck.sub(hip).norm(); side = new V3(1, 0, 0); side = side.sub(spine.mul(side.dot(spine))).norm(); fwd = side.cross(spine).norm(); }
        for (int i = 0; i < 2; i++) {
            double s = i == 0 ? 1 : -1;
            if (!o.arm[i]) continue;
            V3 sh = neck.add(side.mul(s * 0.02)); if (o.body) shoulder[i] = shoulder[i].add(neck.sub(was)).lerp(sh, w * 0.5);
            V3[] a = solve(shoulder[i], shoulder[i].add(o.hand[i].mul(arm * 2 / 0.62)), arm, arm, side.mul(s * 0.9).add(spine.mul(-0.1)).sub(fwd));
            elbow[i] = elbow[i].add(neck.sub(was)).lerp(a[0], w); hand[i] = hand[i].add(neck.sub(was)).lerp(a[1], w);
            if (o.legs) { V3[] l = solve(hip, hip.add(o.foot[i].mul(leg * 2 / 0.703)), leg, leg, fwd.add(side.mul(s * 0.12))); knee[i] = knee[i].lerp(l[0], w); foot[i] = foot[i].lerp(l[1], w); }
        }
        for (int i = 0; i < clothOut.length; i++) clothOut[i] = clothOut[i].add(neck.sub(was));
    }

    private V3 rawHip, rawNeck;

    private void step(StickProfile p, In in, double dt) {
        double ls = p.legs / 100.0, as = p.arms / 100.0, ts = p.torso / 100.0, b = p.bounce / 100.0;
        double leg = 1.02 * ls, torso = 0.49 * ts, arm = 0.68 * as;
        double speed = Math.hypot(in.forward, in.side), run = clamp((speed - 2.5) / 4, 0, 1), going = clamp(speed / 0.8, 0, 1);
        V3 dir = speed < 0.05 ? new V3(0, 0, 1) : new V3(in.side / speed, 0, in.forward / speed);
        boolean wall = in.move == Move.WALL_LEFT || in.move == Move.WALL_RIGHT;
        int fly = in.move != Move.NONE || in.emote >= 0 || in.dead > 0 || in.loose ? 0 : in.fly > FLOAT && (in.use != Use.NONE || in.attack >= 0) ? FLOAT : in.fly; // busy hands let go of it
        double fast = clamp(Math.abs(in.forward) / 11, 0, 1.3), bob = Math.sin(in.time * 2.2);
        flying += ((fly > 0 ? 1 : 0) - flying) * (1 - Math.exp(-dt * 10)); turned += dt * (fly == ROTOR ? 15 + fast * 9 + clamp(in.vy, -3, 8) : 0);
        boolean walking = fly == 0 && (in.ground || wall) && in.move != Move.SLIDE && in.move != Move.RIDE && in.move != Move.SWIM;

        // how hard we're being pushed around, for everything that dangles
        double af = dt > 0 ? clamp((in.forward - lastF) / dt, -60, 60) : 0, aS = dt > 0 ? clamp((in.side - lastS) / dt, -60, 60) : 0, av = dt > 0 ? clamp((in.vy - lastVy) / dt, -90, 90) : 0;
        lastF = in.forward; lastS = in.side; lastVy = in.vy;
        boolean landed = in.ground && !wasGround;
        if (!in.ground) { fell = Math.max(fell, -in.vy); air += dt; }
        if (landed) { // knees give, more after a longer drop; too long and it goes down, or rolls if it was on its way somewhere
            hipV -= 1.2 + clamp(fell, 0, 14) * 0.24;
            if (fell > 13 && in.dead <= 0) { if (speed > 3) rollT = 0; else { slack = 1; hold = clamp((fell - 9) * 0.09, 0.25, 1.1); } }
        }
        if (!in.ground && wasGround && in.vy > 3) hipV += 1.5; // pushing off
        if (in.ground) { fell = 0; air = 0; }
        idle = in.ground && speed < 0.1 && in.attack < 0 && in.use == Use.NONE && in.emote < 0 && !in.crouch && in.move == Move.NONE ? idle + dt : 0;
        rollT = rollT >= 0 && rollT < 0.55 && in.dead <= 0 ? rollT + dt : -1;
        muscles(in, af, aS, dt);
        wasGround = in.ground;

        double stride = mix(1.35, 2.9, run) * ls * (p.run == 2 ? 0.8 : 1);
        if (walking) phase = (phase + speed * dt / stride) % 1;

        // hips
        boolean still = in.ground && in.move == Move.NONE && !in.crouch && in.emote < 0;
        guard += ((in.fight && still ? 1 - going * 0.7 : 0) - guard) * (1 - Math.exp(-dt * 9));
        winded += ((in.tired && !in.fight && still && going < 0.1 && in.use == Use.NONE ? 1 : 0) - winded) * (1 - Math.exp(-dt * 4));
        legRound = mix(0.3, 0.9, guard);
        double style = p.run == 3 ? 0.12 : 0;
        double rest = leg * mix(0.97, 0.93, going) - style - going * run * 0.05;
        rest -= guard * (0.2 + 0.015 * Math.sin(in.time * 4)) * ls + winded * (0.16 + 0.02 * Math.sin(in.time * 5)) * ls;
        rest -= (1 - going) * (in.attack >= 0 || in.weapon ? 0.17 : 0.1) * ls;
        if (in.crouch) rest -= 0.3 * ls;
        if (walking) rest += going * mix(0.014, 0.05, run) * Math.sin(phase * 4 * Math.PI + 0.9) * (p.run == 2 ? 1.8 : 1);
        if (speed < 0.1 && in.ground) rest += Math.sin(in.time * 2.1) * 0.008;
        rest += standing(in, going);
        if (in.move == Move.SLIDE) rest = 0.24;
        if (in.move == Move.CRAWL) rest = 0.5;
        if (rollT >= 0) rest = 0.42;
        if (in.move == Move.RIDE) rest = 0.62;
        if (in.attack == 3 && in.attackT < 0.3) rest -= 0.15;
        if (in.emote == 1) rest += -0.05 + 0.06 * Math.abs(Math.sin(in.emoteT * 7));
        if (in.emote == 2) rest = 0.07;
        if (in.emote == 3) rest += 0.025 * Math.sin(in.emoteT * 26) - 0.04;
        if (in.emote == 13) rest += -0.03 + 0.03 * Math.abs(Math.sin(in.emoteT * 8));
        if (in.emote == 16) rest = 0.16 + 0.05 * Math.sin(in.emoteT * 6);
        if (in.emote == 17) rest = 0.34 + 0.05 * Math.sin(in.emoteT * 1.8) + 0.2 * Math.min(1, in.emoteT);
        if (in.emote == 19) rest -= 0.1;
        if (in.emote == 5) rest += 0.28 * Math.max(0, Math.sin(in.emoteT * 8));
        if (fly > 0) rest = leg * (fly == SURF ? 0.74 - 0.05 * clamp(av / 30, -1, 1) : fly == RIDE ? 0.8 : 1.02) + bob * (fly == CHARGE ? 0.02 : 0.045);
        double k = 260, c = 2 * Math.sqrt(k) * mix(1, 0.5, b);
        hipV += ((rest - hipY) * k - hipV * c) * dt;
        hipY = clamp(hipY + hipV * dt, 0.06, leg * 1.25);

        // leaning
        double wantLean = clamp(in.forward * 0.055, -0.25, 0.4) + af * 0.004, wantSway = clamp(in.side * 0.04, -0.2, 0.2);
        wantLean += guard * 0.16 + winded * (0.75 + 0.06 * Math.sin(in.time * 5));
        wantLean += (1 - going) * (in.weapon ? 0.2 : 0.05);
        if (p.run == 1) wantLean += 0.3 * run;
        if (p.run == 4) wantLean -= 0.12 * run;
        if (p.run == 6) { wantLean += 0.35 * run; wantSway += 0.12 * going * Math.sin(in.time * 3); }
        if (p.run == 7 || p.run == 8 || p.run == 9) wantLean -= 0.8 * clamp(in.forward * 0.055, 0, 0.4);
        if (p.stance == 7) wantLean += 0.28 * (1 - going); if (p.stance == 4) wantLean += 0.1 * (1 - going); if (p.stance == 6) wantLean -= 0.14 * (1 - going); if (p.stance == 2) wantLean -= 0.06 * (1 - going);
        if (in.crouch) wantLean += 0.45;
        if (!in.ground && in.move == Move.NONE) wantLean = clamp(in.forward * 0.04, -0.2, 0.25);
        if (in.move == Move.SLIDE) wantLean = -0.85;
        if (in.move == Move.CRAWL) wantLean = 1.3;
        if (rollT >= 0) wantLean = 0.9;
        if (in.attack >= 0) wantLean += hit(in.attackT) * (in.attack == 3 ? -0.25 : 0.25);
        if (in.emote == 1) wantSway += 0.25 * Math.sin(in.emoteT * 7);
        if (in.emote == 3) wantLean += 0.35;
        if (in.emote == 12) { wantSway -= 0.25; wantLean += 0.25; }
        if (in.emote == 13) wantSway += 0.3 * Math.sin(in.emoteT * 8);
        if (in.emote == 15) wantLean += 0.3;
        if (in.emote == 16) wantLean = 1.3 - 0.14 * Math.sin(in.emoteT * 6);
        if (in.emote == 19) wantLean += 0.35 + 0.35 * Math.sin(in.emoteT * 11);
        if (in.hurt > 0) wantLean -= 0.5 * in.hurt;
        if (fly > 0) { wantLean = fly == RIDE ? 0.12 + 0.5 * fast - clamp(in.vy * 0.03, -0.25, 0.25) : fly == SURF ? 0.14 + 0.2 * fast + af * 0.01 : fly == ROTOR ? -0.06 + 0.05 * bob : 0.05 * bob; wantSway = clamp(in.side * 0.03, -0.3, 0.3) + (fly == SURF ? 0.05 * Math.sin(in.time * 1.7) : 0); }
        double lk = 170, lc = 2 * Math.sqrt(lk) * mix(1, 0.3, b);
        leanV += ((wantLean - lean) * lk - leanV * lc) * dt; lean = clamp(lean + leanV * dt, -1.3, 1.3);
        swayV += ((wantSway - sway) * lk - swayV * lc) * dt; sway = clamp(sway + swayV * dt, -0.8, 0.8);

        rawHip = new V3(0, hipY, 0);
        V3 spine = new V3(0, torso, 0).pitch(lean).roll(sway);
        rawNeck = rawHip.add(spine);

        // feet
        for (int i = 0; i < 2; i++) {
            double s = i == 0 ? 1 : -1, off = s * (0.1 + p.shoulders * 0.0006);
            V3 want;
            double rate = 45;
            boolean planted = false;
            double hang = Math.sin(in.time * 2.2 - 0.9 - i * 0.7);
            if (fly == FLOAT) { want = i == 0 ? rawHip.add(off * 0.8, -leg * (0.74 - 0.1 * fast), 0.13 - 0.22 * fast + 0.02 * hang) : rawHip.add(off * 0.8, -leg * 0.97, -0.1 - 0.1 * fast + 0.035 * hang); rate = 9; }
            else if (fly == RIDE) { want = rawHip.add(s * 0.13, -leg * mix(0.8, 0.6, Math.min(1, fast)), mix(0.16 - i * 0.1, -0.42 - i * 0.08, Math.min(1, fast)) + 0.03 * hang); rate = 10; }
            else if (fly == SURF) { double tilt = clamp(in.vy * 0.05, -0.5, 0.5); double z = (i == 0 ? 0.33 : -0.33) * ls; want = new V3(s * 0.03, 0.05 + z * Math.tan(tilt) + bob * 0.03, z); rate = 30; }
            else if (fly == CHARGE) { want = rawHip.add(off * 0.7, -leg * (0.96 - 0.05 * i), 0.07 * Math.sin(in.time * 9 + i * Math.PI)); rate = 16; }
            else if (fly == ROTOR) { double w = in.time * 2.4 + i * 1.1; want = rawHip.add(off, -leg * (0.95 - 0.06 * i), -0.3 * Math.min(1, fast) + 0.1 * Math.sin(w) + (i == 0 ? 0.08 : -0.05)); rate = 7; }
            else if (rollT >= 0) want = rawHip.add(off, -leg * 0.38, 0.28 - i * 0.08);
            else if (in.move == Move.SLIDE) want = i == 0 ? new V3(0.1, 0.06, leg * 0.95) : new V3(-0.12, 0.05, leg * 0.35);
            else if (in.move == Move.RIDE) want = new V3(s * 0.34, 0.2, 0.28);
            else if (in.move == Move.FLIP || in.emote == 6) want = rawHip.add(off, -leg * 0.42, 0.3 - i * 0.1);
            else if (in.move == Move.DASH) want = rawHip.add(off * 0.6, -leg * (0.95 - i * 0.18), -0.15 - i * 0.12);
            else if (in.move == Move.POUND) want = rawHip.add(off, -leg * (i == 0 ? 0.98 : 0.55), i == 0 ? 0 : 0.25);
            else if (in.move == Move.CLING) want = new V3(s * 0.16, 0.18 + i * 0.3, 0.3);
            else if (in.move == Move.CLIMB) want = new V3(s * 0.12, 0.2 + 0.2 * Math.sin(in.time * 9 + i * Math.PI) * clamp(Math.abs(in.vy), 0, 1), 0.28);
            else if (in.move == Move.SWIM) want = rawHip.add(off, -leg * 0.9, 0.22 * Math.sin(in.time * 12 + i * Math.PI));
            else if (in.emote == 2) want = new V3(s * 0.14, 0.03, leg * 0.8);
            else if (in.emote == 16) want = new V3(s * 0.08, 0.05, -leg * 0.95);
            else if (in.emote == 17) want = rawHip.add(-s * 0.16, -0.08, 0.3);
            else if (!in.ground && !wall) {
                double up = clamp(in.vy / 5, -1, 1);
                want = up > 0 ? rawHip.add(off, -leg * (i == 0 ? 0.5 : 0.92), i == 0 ? 0.24 : -0.25)
                    : rawHip.add(off * 1.6, -leg * 0.84, 0.06 * Math.sin(in.time * 7 + i * Math.PI) * -up + (i == 0 ? 0.24 : -0.24));
                rate = 18;
            } else {
                double st = mix(0.6, 0.36, run), ph = (phase + i * 0.5) % 1, reach = stride * st / 2, z, y;
                if (ph < st) { z = reach - 2 * reach * ph / st; y = 0; }
                else {
                    double u = (ph - st) / (1 - st);
                    z = -reach + 2 * reach * ease(u);
                    y = Math.sin(Math.PI * Math.pow(u, 0.75)) * mix(0.12, p.run == 4 ? 0.5 : 0.4, run) * (p.run == 2 ? 1.5 : p.run == 9 ? 2.2 : p.run == 8 ? 1.6 : p.run == 5 ? 0.35 : 1);
                }
                double open = in.attack >= 0 || in.weapon ? 0.46 : 0.36 + guard * 0.24; // feet well apart, the left one in front
                V3 idle = new V3(off * 1.3, 0, (i == 0 ? open : -open) * ls);
                V3 walk = new V3(off * (p.run == 3 ? 1.5 : 0.9), y, 0).add(dir.mul(z));
                want = idle.lerp(walk, going);
                planted = !wall;
                if (in.move == Move.CRAWL) want = want.add(off * 1.5, 0, -0.35);
                if (speed > 0.1) rate = 90;
                if (in.emote == 1) want = new V3(s * 0.2, Math.max(0, 0.14 * Math.sin(in.emoteT * 7 + i * Math.PI)), 0);
                if (in.emote == 5) want = want.add(0, 0.5 * Math.max(0, Math.sin(in.emoteT * 8)), 0);
            }
            if (planted && in.floor != null) { // whatever is under that foot
                double g = in.floor.at(want.x, want.z);
                if (g < -0.6) { V3 back = new V3(want.x, 0, want.z * 0.25); g = in.floor.at(back.x, back.z); want = g < -0.6 ? want.add(0, -0.2, 0) : new V3(back.x, want.y + g, back.z); } // over an edge
                else want = want.add(0, Math.min(g, 0.75 * ls), 0);
            }
            if (in.attack == 2 && !in.weapon && i == 1) { // a kick
                double t = hit(in.attackT);
                want = want.lerp(rawHip.add(-0.05, 0.12, leg * 0.97), t); rate = 90;
            }
            f[i] = f[i] == null ? want : f[i].lerp(want, 1 - Math.exp(-rate * dt));
        }

        // hands
        double lookY = clamp(in.headYaw, -1.2, 1.2);
        V3 look = new V3(0, 0, 1).pitch(in.headPitch).yaw(lookY);
        int main = in.leftHanded ? 0 : 1;
        for (int i = 0; i < 2; i++) {
            double s = i == 0 ? 1 : -1;
            V3 sh = shoulderAt(p, i);
            boolean held = i == main ? in.holdRight : in.holdLeft, isMain = i == main;
            double swing = Math.sin((phase + (i == 0 ? 0.5 : 0)) * 2 * Math.PI + 0.35) * going;
            V3 want = new V3(s * 0.2, -arm * 0.74 + Math.sin(in.time * 2.1 + i) * 0.012, i == 0 ? 0.2 : -0.16).lerp(
                new V3(s * (0.1 - 0.06 * run), -arm * mix(0.9, 0.46, run) + Math.max(0, swing) * 0.2 * run, 0).add(dir.mul(swing * arm * mix(0.34, 0.58, run))), going);
            if (p.run == 1) want = want.lerp(new V3(s * 0.2, -arm * 0.1, -arm * 0.88), run);
            if (p.run == 2) want = want.lerp(new V3(s * 0.38, arm * (0.45 + 0.35 * Math.sin(in.time * 15 + i * 2)), 0.1), run);
            if (p.run == 3) want = want.lerp(new V3(s * 0.12, -arm * 0.35, 0.34 + swing * 0.08), going);
            if (p.run == 5) want = want.lerp(new V3(s * 0.14, 0.02 + 0.04 * Math.sin(in.time * 5 + i * 2), arm * 0.9), going); // arms out in front
            if (p.run == 6) want = want.lerp(new V3(s * arm * 0.95, 0.04 + 0.08 * s * Math.sin(in.time * 3), -0.02), going);
            if (p.run == 7) { double q = Math.round(swing * 2) / 2.0; want = want.lerp(new V3(s * 0.14, -arm * 0.5, 0.05 + q * arm * 0.6), going); }
            if (p.run == 8) want = want.lerp(new V3(s * (0.3 + 0.03 * Math.sin(in.time * 3)), arm * 0.72, 0.1), going);
            if (p.run == 9) want = want.lerp(new V3(s * 0.12, -arm * 0.35 + Math.max(0, swing) * arm * 0.55, swing * arm * 0.75), going);
            if (p.stance > 0 && still && going < 0.9 && !held) { // how you stand about
                V3 st = switch (p.stance) {
                    case 1 -> rawHip.add(s * 0.1, 0.08, 0.05).sub(sh);
                    case 2 -> new V3(-s * 0.1, -0.24 - i * 0.03, 0.17 + i * 0.03);
                    case 3 -> isMain ? new V3(s * 0.16, -0.08 + 0.012 * Math.sin(in.time * 4 + 1), 0.18) : new V3(s * 0.08, -0.01 + 0.012 * Math.sin(in.time * 4), 0.42);
                    case 4 -> new V3(-s * 0.02, -arm * 0.72, 0.2 + 0.015 * Math.sin(in.time * 3 + i));
                    case 5 -> isMain ? new V3(s * 0.1, 0.2, 0.17) : new V3(s * 0.08, -arm * 0.97, 0.02);
                    case 6 -> new V3(s * 0.26, -arm * 0.78, -0.16);
                    default -> new V3(s * 0.05, -arm * 0.93, 0.16);
                };
                want = want.lerp(st, 1 - going);
            }
            if (p.run == 4 && i != main) want = want.lerp(new V3(0.05, arm * 0.1, arm * 0.92), run);
            if (guard > 0.01) want = want.lerp(isMain ? new V3(s * 0.16, -0.1 + 0.012 * Math.sin(in.time * 4 + 1), 0.16) : new V3(s * 0.08, -0.02 + 0.012 * Math.sin(in.time * 4), 0.44), guard * (held ? 0.3 : 1));
            if (winded > 0.01 && !held) want = want.lerp(rawHip.add(s * 0.14, -leg * 0.36, 0.32).sub(sh), winded);
            if (held) want = want.lerp(new V3(s * 0.12, -arm * 0.55, 0.3 + swing * 0.1), 0.7);
            double stiff = 420, damp = mix(1, 0.42, b);
            if (!in.ground && !wall) {
                double up = clamp(in.vy / 6, -1, 1);
                want = up > 0 ? new V3(s * 0.3, -arm * 0.35, -0.25 * up) : new V3(s * arm * 0.62, arm * (-0.25 + 0.3 * -up) + 0.05 * Math.sin(in.time * 8 + i * Math.PI) * -up, (i == 0 ? 0.26 : -0.26) + 0.08 * Math.cos(in.time * 8 + i * Math.PI) * -up); // arms out for balance
            }
            if (idle > 9 && !held) switch ((int) (idle / 9) % 4) { // gets bored
                case 1 -> want = rawHip.add(s * 0.1, 0.1, 0.04).sub(sh); // hands on hips
                case 2 -> want = isMain ? new V3(-s * 0.02, 0.06, 0.2) : new V3(-s * 0.12, -0.27, 0.16); // thinking
                case 3 -> want = new V3(-s * 0.1, -0.24 - i * 0.03, 0.17 + i * 0.03); // arms crossed
                default -> {}
            }
            if (rollT >= 0) want = new V3(s * 0.1, -arm * 0.55, 0.32);
            if (in.move == Move.CRAWL) want = new V3(s * 0.26, 0.03 + Math.max(0, swing) * 0.1, rawNeck.z + 0.12 + swing * 0.3).sub(sh);
            switch (in.move) {
                case FLIP -> want = new V3(s * 0.12, -arm * 0.62, 0.34);
                case SLIDE -> want = i == 0 ? new V3(0.25, -arm * 0.1, 0.45) : new V3(-0.3, -0.42, -0.35);
                case DASH -> want = i == main ? new V3(s * 0.05, arm * 0.95, 0.1) : new V3(s * 0.12, -arm * 0.9, -0.1);
                case POUND -> want = new V3(s * 0.22, arm * 0.85, -0.1);
                case CLING -> want = new V3(s * 0.16, arm * (i == 0 ? 0.75 : 0.45), 0.3);
                case CLIMB -> want = new V3(s * 0.12, arm * (0.55 + 0.3 * Math.sin(in.time * 9 + i * Math.PI) * clamp(Math.abs(in.vy), 0, 1)), 0.3);
                case RIDE -> want = new V3(s * 0.1, -0.32, 0.4);
                case SWIM -> { double a = in.time * 7 + i * Math.PI; want = new V3(s * 0.2, Math.cos(a) * arm * 0.85, Math.sin(a) * arm * 0.6 + 0.1); }
                case WALL_LEFT, WALL_RIGHT -> { if ((i == 0) == (in.move == Move.WALL_LEFT)) want = new V3(s * arm * 0.85, 0.1, 0.15); }
                default -> {}
            }
            if (fly > 0) want = switch (fly) {
                case RIDE -> rawHip.add(0, -0.03, 0).add(along(in).mul((isMain ? 0.3 : 0.42) * as + 0.06)).add(s * 0.05, 0.04, 0).sub(sh); // both hands on it, in front
                case SURF -> new V3(s * 0.12, 0.02 + 0.07 * Math.sin(in.time * 1.7 + i * Math.PI), (i == 0 ? 1 : -1) * arm * 0.85).add(0, -clamp(in.vy * 0.02, -0.15, 0.15), 0); // for balance
                case CHARGE -> new V3(s * 0.02 - s * p.shoulders * 0.0018, arm * (isMain ? 0.97 : 0.82), 0.06);
                case ROTOR -> isMain ? new V3(s * 0.03, arm * 0.97, 0.04) : new V3(s * 0.34, -arm * 0.6 + 0.05 * hang(in, i), -0.1 - 0.15 * fast);
                default -> isMain ? new V3(s * 0.2, -arm * 0.3 + 0.03 * hang(in, i), 0.34) : new V3(s * 0.3, -arm * (0.72 - 0.15 * fast) + 0.04 * hang(in, i), -0.08 - 0.25 * fast);
            };
            switch (in.use) {
                case BOW -> want = isMain ? look.mul(0.16).add(s * 0.06, 0.1, -0.02 - 0.16 * clamp(in.useT, 0, 1)) : look.mul(arm * 0.97).add(0, 0.05, 0);
                case EAT -> { if (isMain) want = new V3(-s * 0.02, 0.1 + 0.025 * Math.sin(in.time * 22), 0.24); }
                case BLOCK -> { if (!isMain || in.holdRight) want = new V3(s * 0.04 - 0.04, -0.06, 0.4); }
                case POINT -> { if (isMain) want = look.mul(arm * 0.96); }
                case CARRY -> want = new V3(s * 0.2, arm * 0.97, 0.05);
                case RAISE -> { if (isMain) want = new V3(s * 0.12, arm * 0.95, 0.1); }
                default -> {}
            }
            if (in.attack >= 0) {
                double t = clamp(in.attackT, 0, 1), go = hit(t);
                if (in.weapon && isMain) { // the blade goes through an arc
                    double a = ease(t * 1.35);
                    V3 arc = switch (in.attack) {
                        case 0 -> new V3(0, 0.05, arm * 0.95).yaw(mix(-1.7, 1.3, a)).add(0, 0.25 * (0.5 - a), 0);
                        case 1 -> new V3(0, -0.02, arm * 0.95).yaw(mix(1.4, -1.6, a)).add(0, -0.2 * (0.5 - a), 0);
                        case 2 -> new V3(0, arm * 0.95, 0).pitch(mix(-0.7, 2.5, a));
                        default -> new V3(0, -arm * 0.95, 0).pitch(mix(0.6, -2.9, a));
                    };
                    want = arc.add(look.mul(0.1)); stiff = 2600; damp = 0.95;
                } else if (!in.weapon) {
                    boolean mine = in.attack == 0 && isMain || in.attack == 1 && !isMain || in.attack == 3;
                    if (in.attack == 3 && isMain) want = new V3(s * 0.1, -arm * 0.7, 0.15).lerp(new V3(s * 0.02, arm * 0.93, 0.25), ease(t * 2.4));
                    else if (mine) want = new V3(s * 0.12, -0.14, 0.14).lerp(look.mul(arm * 1.0), go);
                    else want = new V3(s * 0.14, -0.08, 0.26);
                    stiff = 2600; damp = 0.95;
                }
            }
            double e = in.emoteT;
            switch (in.emote) {
                case 0 -> { if (isMain) want = new V3(s * (0.24 + 0.14 * Math.sin(e * 12)), arm * 0.8, 0.08); }
                case 1 -> want = new V3(s * (0.28 + 0.1 * Math.cos(e * 7)), arm * 0.55 * Math.sin(e * 7 + i * Math.PI), 0.25);
                case 2 -> want = new V3(s * 0.22, -arm * 0.82, -0.22);
                case 3 -> want = i == 0 ? new V3(0.02, -0.3, 0.2) : new V3(-0.1, -0.1, 0.38);
                case 4 -> { if (isMain) want = look.mul(arm); }
                case 5 -> want = new V3(s * 0.25, arm * 0.85, 0.03);
                case 7 -> want = new V3(s * 0.2, 0.2, -0.12);
                case 8 -> want = new V3(-s * (0.13 - 0.13 * Math.abs(Math.sin(e * 9))), -0.02, 0.34);
                case 9 -> want = new V3(s * (0.3 + 0.02 * Math.sin(e * 5)), 0.17 + 0.05 * Math.sin(e * 2.5), 0.02);
                case 10 -> { double up = Math.min(1, e * 4) * (0.75 + 0.25 * Math.sin(Math.min(e, 3) * 5)); want = new V3(s * 0.34, -0.3 + 0.24 * up, 0.12); }
                case 11, 18 -> want = new V3(s * arm * 0.98, 0.03, 0);
                case 12 -> want = isMain ? new V3(-s * 0.16, 0.2, 0.2) : new V3(s * arm * 0.85, arm * 0.45, 0.05);
                case 13 -> { double q = Math.sin(e * 8); want = new V3(q * 0.42 + s * 0.04, -arm * 0.72, (((int) (e * 8 / Math.PI) % 2 == 0) == (i == 0) ? 0.2 : -0.2)); }
                case 14 -> want = isMain ? new V3(s * 0.1, 0.2, 0.16) : new V3(s * 0.08, -arm * 0.97, 0.02);
                case 15 -> want = isMain ? new V3(-s * 0.04, 0.16, 0.22) : new V3(s * 0.1, -arm * 0.8, 0.12);
                case 16 -> want = new V3(rawNeck.x + s * 0.2, 0.04, rawNeck.z + 0.05).sub(sh);
                case 17 -> want = new V3(s * 0.3, -arm * 0.55, 0.26);
                case 19 -> want = new V3(s * 0.2, -arm * 0.35 + 0.05 * Math.sin(e * 11), 0.3);
                default -> {}
            }
            want = sh.add(want);
            if (h[i] == null) h[i] = want;
            V3 push = new V3(-aS, -av * 0.25, -af).mul(0.55 * b);
            double cc = 2 * Math.sqrt(stiff) * damp;
            hv[i] = hv[i].add(want.sub(h[i]).mul(stiff * dt)).add(push.mul(dt)).sub(hv[i].mul(Math.min(0.9, cc * dt)));
            h[i] = h[i].add(hv[i].mul(dt));
            V3 d = h[i].sub(sh);
            if (d.len() > arm) h[i] = sh.add(d.norm().mul(arm));
        }

        // the whole body tipping over
        double wp = 0, wr = 0;
        switch (in.move) {
            case DASH -> wp = 1.25;
            case SWIM -> wp = 1.35 + in.headPitch * 0.8;
            case WALL_LEFT -> wr = -0.42;
            case WALL_RIGHT -> wr = 0.42;
            case SLEEP -> wp = -Math.PI / 2;
            default -> {}
        }
        if (in.emote == 7) wp = -Math.PI / 2;
        if (fly == FLOAT) wp = 0.95 * Math.min(1, fast) * Math.signum(in.forward); if (fly == CHARGE) wp = 1.38 - clamp(in.vy * 0.05, -0.4, 0.5); if (fly == ROTOR) wp = 0.35 * Math.min(1, fast) * Math.signum(in.forward);
        if (fly > 0) wr = clamp(-in.side * 0.03, -0.35, 0.35);
        double r = 1 - Math.exp(-(fly > 0 || flying > 0.1 ? 7 : 14) * dt);
        bodyPitch += (wp - bodyPitch) * r; bodyRoll += (wr - bodyRoll) * r;
        hold(in, fly, fast, bob, dt);
        whirl = in.emote == 11 ? in.emoteT * 9 : 0;
        spin = in.move == Move.FLIP ? 2 * Math.PI * ease(in.moveTime / 0.5) : in.emote == 6 ? -2 * Math.PI * ease(in.emoteT / 0.7) : rollT >= 0 ? 2 * Math.PI * ease(rollT / 0.55) : 0;

        // cloth: every link trails behind the one before it
        V3 wind = new V3(-in.side * 0.16, -1 - clamp(in.vy, -14, 8) * 0.16, -0.18 - in.forward * 0.3);
        V3 at = rawNeck;
        for (int i = 0; i < cloth.length; i++) {
            V3 d = wind.add(0.16 * Math.sin(in.time * 6 - i * 0.9), 0.1 * Math.sin(in.time * 7.3 - i), -0.03).norm();
            V3 want = at.add(d.mul(i == 0 ? 0.04 : 0.13));
            cloth[i] = cloth[i] == null ? want : cloth[i].lerp(want, 1 - Math.exp(-dt * (26 - i * 2)));
            V3 l = cloth[i].sub(at);
            if (l.len() > 0.15) cloth[i] = at.add(l.norm().mul(0.15));
            at = cloth[i];
        }
    }

    private static double hang(In in, int i) { return Math.sin(in.time * 2.2 - 0.6 - i); }
    private static V3 along(In in) { double t = clamp(in.vy * 0.05, -0.55, 0.55) + 0.1; return new V3(0, Math.sin(t), Math.cos(t)); }
    private int held;
    /** Where the staff goes. The place follows in finish(), once the body is where it's going to be. */
    private void hold(In in, int fly, double fast, double bob, double dt) {
        boolean busy = in.use != Use.NONE || in.attack >= 0;
        staffed += ((fly > 0 && !busy ? 1 : 0) - staffed) * (1 - Math.exp(-dt * (busy ? 30 : 9))); if (staffed < 0.004) staffed = 0;
        if (fly == 0) return;
        held = fly; V3 f = new V3(0, 0, 1), up = switch (fly) {
            case RIDE, SURF, CHARGE -> along(in);
            case ROTOR -> new V3(Math.cos(turned), 0.06 * Math.sin(turned), Math.sin(turned));
            default -> new V3(0, 1, 0.16 + 0.03 * bob).norm().pitch(0.9 * Math.min(1.1, fast) * Math.signum(in.forward));
        };
        double r = fly == ROTOR && staffed > 0.5 ? 1 : 1 - Math.exp(-dt * 12);
        staff = staff.lerp(up, r).norm(); V3 front = fly == FLOAT ? f.mul(-1) : new V3(0, 1, 0); staffFront = staffFront.lerp(front, 1 - Math.exp(-dt * 12));
    }

    private V3 shoulderAt(StickProfile p, int i) { return rawNeck.add((i == 0 ? 1 : -1) * p.shoulders * 0.0022, -0.03, 0); }

    private double lift;
    private V3 body(V3 v, double pivot) {
        V3 q = v.add(0, -pivot, 0);
        if (whirl != 0) q = q.yaw(whirl); if (spin != 0) q = q.pitch(spin);
        if (bodyPitch != 0) q = q.pitch(bodyPitch);
        if (bodyRoll != 0) q = q.roll(bodyRoll);
        return q.add(0, pivot + lift, 0);
    }

    private V3[] clothOut;
    public V3[] cloth() { return clothOut; }

    /** Hips go down when a foot has to reach a lower step, and up a little for a higher one. */
    private double standing(In in, double going) {
        if (in.floor == null || !in.ground || f[0] == null) return 0;
        double a = clamp(in.floor.at(f[0].x, f[0].z), -0.6, 0.75), b = clamp(in.floor.at(f[1].x, f[1].z), -0.6, 0.75);
        if (a <= -0.6) a = 0; if (b <= -0.6) b = 0;
        return Math.min(0, Math.min(a, b)) * 0.45 + Math.max(0, Math.max(a, b)) * 0.12;
    }

    // ---- what happens when it isn't in control: points with weight, held together by the bones and pulled into the pose by the muscles

    /** 0 = in full control, 1 = a rag. */
    private double slack, hold;
    private V3[] q, qv;
    private double pf, ps, pv;

    /** When do the muscles let go? */
    private void muscles(In in, double af, double aS, double dt) {
        double want = 0;
        if (in.dead > 0 || in.loose) want = 1;
        else if (!in.ground && in.move == Move.NONE && in.vy < -18) want = clamp((-in.vy - 18) / 10, 0, 0.95); // a long way down
        if (in.hurt > 0.9 && lastHurt <= 0.9) { double k = Math.hypot(in.forward, in.side); slack = Math.max(slack, clamp(0.2 + k * 0.06, 0, 0.95)); hold = Math.max(hold, 0.1 + k * 0.07); }
        lastHurt = in.hurt;
        hold -= dt;
        if (want > slack) slack += (want - slack) * (1 - Math.exp(-dt * (want == 1 ? 30 : 7)));
        else if (hold <= 0) slack = Math.max(want, slack - dt * (Math.hypot(in.forward, in.side) > 1 ? 2.6 : 1.5)); // getting up, quicker if there's somewhere to go
    }
    private double lastHurt;
    /** How little control it has, for whoever wants to know. */
    public double slack() { return slack; }

    private void rag(StickProfile p, In in, double dt) {
        V3[] pose = {hip, neck, head, elbow[0], elbow[1], hand[0], hand[1], knee[0], knee[1], foot[0], foot[1]};
        if (slack < 0.02) { q = null; pf = in.forward; ps = in.side; pv = in.vy; return; }
        if (q == null) { // starts from the pose, turning over the way it's going
            q = pose.clone(); qv = new V3[q.length];
            V3 mid = hip.lerp(neck, 0.4);
            double turn = clamp(in.forward * 0.9, -7, 7) + (in.ground ? 0 : 2.5);
            for (int i = 0; i < q.length; i++) { V3 d = q[i].sub(mid); qv[i] = new V3(-in.side * 0.15 * d.y, -d.z * turn, d.y * turn); }
        }
        double leg = 0.51 * p.legs / 100, arm = 0.34 * p.arms / 100, torso = 0.49 * p.torso / 100, hr = p.headR();
        double[] bone = {0, 1, torso, 1, 2, p.headUp(), 1, 3, arm, 1, 4, arm, 3, 5, arm, 4, 6, arm, 0, 7, leg, 0, 8, leg, 7, 9, leg, 8, 10, leg};
        // our frame moves with the figure, so its speeding up and slowing down is felt the other way round
        double ax = clamp((in.side - ps) / dt, -160, 160), ay = clamp((in.vy - pv) / dt, -200, 200), az = clamp((in.forward - pf) / dt, -160, 160);
        pf = in.forward; ps = in.side; pv = in.vy;
        double g = in.ground ? -26 : -26 - clamp(ay, -26, 40);
        if (!in.ground && in.loose) g = -26;
        double grip = Math.pow(1 - slack, 1.6);
        int n = 3; double h = dt / n;
        for (int s = 0; s < n; s++) {
            V3[] old = q.clone();
            if (!in.ground && !in.loose && slack > 0.35) { // head over heels, the way it's going
                V3 c = q[0].lerp(q[1], 0.5); double t = (in.forward < -0.5 ? -1 : 1) * (13 + 4 * Math.min(8, Math.abs(in.forward))) * slack * h;
                for (int i = 0; i < 3; i++) { V3 d = q[i].sub(c); qv[i] = qv[i].add(new V3(0, -d.z * t, d.y * t)); }
                for (int i = 7; i < 11; i++) { V3 d = q[i].sub(c); qv[i] = qv[i].add(new V3(0, -d.z * t, d.y * t).mul(0.5)); }
            }
            for (int i = 0; i < q.length; i++) {
                boolean light = i >= 3;
                V3 air = new V3(-in.side - qv[i].x, -in.vy - qv[i].y, -in.forward - qv[i].z).mul(in.ground ? 0 : light ? 0.9 : 0.35);
                V3 a = new V3(-ax * 0.5, g, -az * 0.5).add(air);
                if (!in.ground && slack > 0.3) a = a.add(new V3(Math.sin(in.time * 5 + i * 1.9), Math.sin(in.time * 6.3 + i), Math.cos(in.time * 4.4 + i * 2.3)).mul(light ? 4 : 1.5)); // thrown about
                qv[i] = qv[i].add(a.mul(h)).mul(1 - 0.8 * h);
                q[i] = q[i].add(qv[i].mul(h)).lerp(pose[i], 1 - Math.exp(-h * 38 * grip));
            }
            for (int k = 0; k < 6; k++) {
                for (int b = 0; b < bone.length; b += 3) {
                    int i = (int) bone[b], j = (int) bone[b + 1];
                    V3 d = q[j].sub(q[i]); double l = Math.max(1e-4, d.len()), off = (l - bone[b + 2]) / l, wi = i <= 1 ? 0.35 : 0.5;
                    q[i] = q[i].add(d.mul(off * wi)); q[j] = q[j].sub(d.mul(off * (1 - wi)));
                }
                apart(2, 0, torso + hr * 0.5); apart(7, 8, 0.1); apart(9, 0, leg * 0.5); apart(10, 0, leg * 0.5); apart(5, 1, arm * 0.45); apart(6, 1, arm * 0.45);
                for (int i = 0; i < q.length; i++) { // the ground
                    double r = i == 2 ? hr : p.limbR(), fl = !in.ground ? -99 : in.floor == null ? 0 : in.floor.at(q[i].x, q[i].z);
                    if (fl > 1.1) fl = 0; // that's a wall, not a floor
                    if (in.ground && q[i].y < fl + r) { q[i] = new V3(mixed(q[i].x, old[i].x), fl + r, mixed(q[i].z, old[i].z)); }
                }
            }
            // stay around where the figure really is
            V3 mid = q[0].lerp(q[1], 0.5), pull = new V3(-mid.x, in.ground ? 0 : 0.95 - mid.y, -mid.z).mul(1 - Math.exp(-h * (in.ground ? 5 : 9)));
            for (int i = 0; i < q.length; i++) { V3 moved = q[i]; qv[i] = moved.sub(old[i]).mul(1 / h); if (qv[i].len() > 14) qv[i] = qv[i].norm().mul(14); q[i] = moved.add(pull); }
        }
        hip = q[0]; neck = q[1]; head = q[2];
        V3 shift0 = shoulder[0].sub(pose[1]).mul(grip), shift1 = shoulder[1].sub(pose[1]).mul(grip);
        shoulder[0] = neck.add(shift0); shoulder[1] = neck.add(shift1);
        for (int i = 0; i < 2; i++) { elbow[i] = q[3 + i]; hand[i] = q[5 + i]; knee[i] = q[7 + i]; foot[i] = q[9 + i]; }
        chest = hip.lerp(neck, 0.55).add(chest.sub(pose[0].lerp(pose[1], 0.55)).mul(grip));
        up = head.sub(neck).norm();
        V3 fwd = face.sub(up.mul(face.dot(up))); face = fwd.len() < 0.05 ? new V3(0, -up.z, up.y).norm() : fwd.norm();
        V3 move = neck.sub(pose[1]);
        for (int i = 0; i < clothOut.length; i++) clothOut[i] = clothOut[i].add(move);
    }
    private static double mixed(double now, double was) { return now + (was - now) * 0.3; }
    private void apart(int a, int b, double least) {
        V3 d = q[b].sub(q[a]); double l = Math.max(1e-4, d.len());
        if (l < least) { V3 m = d.mul((l - least) / l * 0.5); q[a] = q[a].add(m); q[b] = q[b].sub(m); }
    }

    private void finish(StickProfile p, In in) {
        double leg = 0.51 * p.legs / 100, arm = 0.34 * p.arms / 100;
        boolean lying = in.emote == 7 || in.move == Move.SLEEP;
        double level = bodyPitch * flying;
        double pivot = lying ? 0.06 : in.move == Move.SWIM ? 0.35 : rollT >= 0 ? 0.45 : spin != 0 || Math.abs(bodyPitch) > 0.01 && in.move == Move.DASH ? rawHip.y + 0.15 : Math.abs(bodyPitch) > 0.01 ? 0.3 : 0.1;
        pivot = mix(pivot, rawHip.y + 0.15, clamp(flying, 0, 1));
        lift = 0;
        hip = body(rawHip, pivot); neck = body(rawNeck, pivot);
        V3 look = new V3(0, 0, 1).pitch(in.headPitch * 0.9 - level * 0.95).yaw(clamp(in.headYaw, -1.4, 1.4));
        V3 tip = new V3(0, 1, 0).pitch(in.headPitch * 0.35 + lean * 0.35 - level * 0.55 + (in.emote == 3 ? 0.2 * Math.sin(in.emoteT * 26) : in.emote == 19 ? 0.7 * Math.sin(in.emoteT * 11) : in.emote == 15 ? 0.3 : in.emote == 12 ? 0.5 : 0)).roll(sway * 0.5);
        V3 rawHead = rawNeck.add(tip.mul(p.headUp()));
        head = body(rawHead, pivot);
        up = body(rawHead.add(tip), pivot).sub(head).norm();
        face = body(rawHead.add(look), pivot).sub(head).norm();
        if (rollT >= 0) { // over its back, not through the floor
            double low = Math.min(head.y - p.headR(), Math.min(hip.y, neck.y) - p.limbR());
            for (int i = 0; i < 2; i++) low = Math.min(low, body(f[i], pivot).y - p.limbR());
            lift = Math.max(0, -low);
        } else lift = 0;
        chest = body(rawHip.lerp(rawNeck, 0.55).add(0, 0, -0.015 - lean * 0.06), pivot);
        for (int i = 0; i < 2; i++) {
            double s = i == 0 ? 1 : -1;
            V3[] a = solve(rawHip, f[i], leg, leg, new V3(s * 0.12, 0, 1));
            V3[] q = solve(shoulderAt(p, i), h[i], arm, arm, new V3(s * 0.9, -0.1, -1));
            knee[i] = body(a[0], pivot); foot[i] = body(a[1], pivot);
            shoulder[i] = body(shoulderAt(p, i), pivot); elbow[i] = body(q[0], pivot); hand[i] = body(q[1], pivot);
        }
        if (lift > 0) { hip = hip.add(0, lift, 0); neck = neck.add(0, lift, 0); head = head.add(0, lift, 0); }
        int m = in.leftHanded ? 0 : 1;
        staffAt = held == RIDE ? hip.add(0, -0.03, 0).add(staff.mul(0.12)) : held == SURF ? foot[0].lerp(foot[1], 0.5).add(0, -0.07, 0) : held == CHARGE ? hand[0].lerp(hand[1], 0.5).sub(staff.mul(0.1)) : hand[m];
        V3[] out = new V3[cloth.length];
        for (int i = 0; i < out.length; i++) out[i] = body(cloth[i], pivot);
        clothOut = out;
    }

    /** Straight bones with the corner between them rounded off (round = how much of each bone is bent). n pieces, so n + 1 points. */
    public static V3[] curve(V3 a, V3 joint, V3 b, int n, double round) {
        V3 p = joint.lerp(a, round), q = joint.lerp(b, round);
        V3[] out = new V3[n + 1];
        out[0] = a; out[n] = b;
        for (int i = 1; i < n; i++) { double t = (i - 1) / (n - 2.0), u = 1 - t; out[i] = p.mul(u * u).add(joint.mul(2 * u * t)).add(q.mul(t * t)); }
        return out;
    }

    /** Two bones from a to (as near as possible) the target, bending towards the pole. Gives the joint and the end. */
    static V3[] solve(V3 a, V3 to, double l1, double l2, V3 pole) {
        V3 d = to.sub(a);
        double len = clamp(d.len(), Math.abs(l1 - l2) + 0.02, (l1 + l2) * 0.999);
        V3 n = d.norm();
        double x = (l1 * l1 - l2 * l2 + len * len) / (2 * len), y = Math.sqrt(Math.max(0, l1 * l1 - x * x));
        V3 side = pole.sub(n.mul(pole.dot(n)));
        if (side.len() < 1e-3) side = new V3(0, 1, 0).sub(n.mul(n.y));
        return new V3[]{a.add(n.mul(x)).add(side.norm().mul(y)), a.add(n.mul(len))};
    }
}
