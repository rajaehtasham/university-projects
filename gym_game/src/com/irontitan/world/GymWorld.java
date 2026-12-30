package com.irontitan.world;

import com.irontitan.audio.SoundFX;
import com.irontitan.entities.GymCharacter;
import com.irontitan.entities.GymMember;
import com.irontitan.entities.NpcPersonality;
import com.irontitan.entities.Player;
import com.irontitan.equipment.*;
import com.irontitan.model.AttackEffect;
import com.irontitan.model.FloatingText;
import com.irontitan.model.MuscleGroup;
import com.irontitan.model.Particle;
import com.irontitan.model.QuestManager;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Represents the complete interactive gym floor, containing zones, equipment,
 * AI gym members, combat resolution, particles, and camera-space rendering.
 */
public class GymWorld {

    private final int width = 1800;
    private final int height = 1160;
    private final Random rng = new Random();

    private final Player player;
    private final List<GymEquipment> equipmentList = new ArrayList<>();
    private final List<GymMember> members = new ArrayList<>();
    private final List<FloatingText> floatingTexts = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
    private final List<AttackEffect> effects = new ArrayList<>();
    private final QuestManager questManager = new QuestManager();

    private GymMember bouncer;
    private int unprovokedAssaults = 0;

    private double screenShakeTimer = 0.0;
    private double screenShakeIntensity = 0.0;
    private double fanAngle = 0.0;
    private String bannerMessage = "Welcome to IRON TITAN GYM! Press [V] to switch FPP/TPP views, [E] for equipment!";
    private double bannerTimer = 6.0;

    private final Rectangle boxingRingBounds = new Rectangle(1240, 690, 410, 340);

    public GymWorld() {
        this.player = new Player("Titan Rookie", 900, 560);
        populateEquipment();
        populateMembers();
    }

    private void populateEquipment() {
        // FREE WEIGHTS ZONE (Top-Left: 60..620, 60..520)
        equipmentList.add(new BenchPress("bench_1", 110, 120));
        equipmentList.add(new BenchPress("bench_2", 240, 120));
        equipmentList.add(new SquatRack("squat_1", 390, 120));
        equipmentList.add(new DeadliftPlatform("deadlift_1", 130, 320));
        equipmentList.add(new DumbbellRack("dumbbell_1", 350, 330));

        // MACHINES & CABLES ZONE (Top-Right: 660..1740, 60..520)
        equipmentList.add(new LatPulldownMachine("lat_1", 740, 125));
        equipmentList.add(new LegPressMachine("legpress_1", 890, 120));
        equipmentList.add(new CableTower("cable_1", 1070, 130));
        equipmentList.add(new PullUpDipStation("pullup_1", 1280, 125));
        equipmentList.add(new BenchPress("bench_3", 1460, 120));
        equipmentList.add(new DumbbellRack("dumbbell_2", 1440, 325));
        equipmentList.add(new SquatRack("squat_2", 1060, 310));

        // CARDIO ZONE (Bottom-Left: 60..620, 590..1100)
        equipmentList.add(new Treadmill("treadmill_1", 110, 680));
        equipmentList.add(new Treadmill("treadmill_2", 215, 680));
        equipmentList.add(new StationaryBike("bike_1", 335, 690));
        equipmentList.add(new RowingMachine("row_1", 455, 680));
        equipmentList.add(new StationaryBike("bike_2", 210, 890));

        // RECOVERY & LOCKER LOUNGE (Bottom-Center: 660..1160, 620..1100)
        equipmentList.add(new ShakeBar("shakebar_1", 740, 720));
        equipmentList.add(new PhysiqueMirror("mirror_1", 955, 725));

        // COMBAT & BOXING ZONE (Bottom-Right: 1200..1740, 590..1100)
        equipmentList.add(new HeavyBag("bag_1", 1280, 560));
        equipmentList.add(new HeavyBag("bag_2", 1420, 560));
    }

    private void populateMembers() {
        members.add(new GymMember("Big Marcus", NpcPersonality.POWERLIFTER, 250, 260, 24.0,
                new Color(172, 118, 84), new Color(26, 22, 20),
                "Deadlifts and squats built these shoulders. Wanna test your power?"));

        members.add(new GymMember("Chad", NpcPersonality.GYM_BRO, 460, 250, 17.0,
                new Color(238, 192, 152), new Color(196, 152, 62),
                "Everyday is chest day bro! Try the Bench Press or Cable Flyes!"));

        members.add(new GymMember("Elena", NpcPersonality.CARDIO_PRO, 310, 840, 15.0,
                new Color(242, 202, 172), new Color(92, 42, 32),
                "Treadmills, bikes, and rowers keep your energy bar regenerating fast."));

        members.add(new GymMember("Coach Kai", NpcPersonality.BOXER, 1340, 780, 27.0,
                new Color(224, 174, 132), new Color(24, 24, 28),
                "Hit the Heavy Bags to build Combat skill, then spar me in the ring!"));

        members.add(new GymMember("Mia", NpcPersonality.CROSSFITTER, 880, 320, 19.0,
                new Color(232, 182, 146), new Color(165, 58, 72),
                "Pull-ups, squats, rowing—true athletes master every station."));

        members.add(new GymMember("Rex", NpcPersonality.RIVAL, 1490, 850, 22.0,
                new Color(216, 166, 128), new Color(40, 32, 32),
                "Don't get in my way unless you're ready to eat a heavy hook."));

        members.add(new GymMember("Tiny Tim", NpcPersonality.FRIENDLY, 840, 860, 10.5,
                new Color(244, 208, 182), new Color(110, 78, 48),
                "I just started today! If you're hurt, grab a shake at the Shake Bar."));

        members.add(new GymMember("Viktor", NpcPersonality.POWERLIFTER, 1200, 310, 31.0,
                new Color(238, 196, 168), new Color(70, 62, 58),
                "Strongest lifter in the east wing. Respect the iron."));

        this.bouncer = new GymMember("Bouncer Tank", NpcPersonality.SECURITY, 900, 960, 38.0,
                new Color(148, 98, 68), new Color(20, 20, 22),
                "I keep the peace in Iron Titan Gym. Only fight fair spars!");
        members.add(bouncer);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public Player getPlayer() { return player; }
    public List<GymEquipment> getEquipmentList() { return equipmentList; }
    public List<GymMember> getMembers() { return members; }
    public QuestManager getQuestManager() { return questManager; }
    public double getRecoverySpawnX() { return 860; }
    public double getRecoverySpawnY() { return 880; }
    public String getBannerMessage() { return bannerTimer > 0 ? bannerMessage : null; }
    public double getScreenShakeIntensity() { return screenShakeTimer > 0 ? screenShakeIntensity : 0.0; }

    public void notifyBanner(String msg) {
        this.bannerMessage = msg;
        this.bannerTimer = 4.2;
    }

    public void triggerScreenShake(double intensity, double duration) {
        this.screenShakeIntensity = Math.max(this.screenShakeIntensity, intensity);
        this.screenShakeTimer = Math.max(this.screenShakeTimer, duration);
    }

    public void spawnFloatingText(FloatingText ft) {
        floatingTexts.add(ft);
    }

    public void spawnEffect(AttackEffect effect) {
        effects.add(effect);
    }

    public void spawnChalkBurst(double x, double y, int count) {
        for (int i = 0; i < count; i++) {
            double vx = (rng.nextDouble() - 0.5) * 110;
            double vy = (rng.nextDouble() - 0.5) * 80 - 20;
            particles.add(new Particle(x, y, vx, vy, 5 + rng.nextDouble() * 4,
                    new Color(238, 242, 248), 0.45 + rng.nextDouble() * 0.25, false));
        }
    }

    public void spawnSweatParticles(double x, double y, int count) {
        for (int i = 0; i < count; i++) {
            double vx = (rng.nextDouble() - 0.5) * 90;
            double vy = -40 - rng.nextDouble() * 75;
            particles.add(new Particle(x, y - 10, vx, vy, 4 + rng.nextDouble() * 3,
                    new Color(135, 225, 255), 0.55 + rng.nextDouble() * 0.25, true));
        }
    }

    public void spawnImpactSparks(double x, double y, int count) {
        for (int i = 0; i < count; i++) {
            double a = rng.nextDouble() * Math.PI * 2;
            double spd = 70 + rng.nextDouble() * 140;
            particles.add(new Particle(x, y, Math.cos(a) * spd, Math.sin(a) * spd, 5 + rng.nextDouble() * 4,
                    new Color(255, 210, 82), 0.35 + rng.nextDouble() * 0.2, false));
        }
    }

    public void update(double dt) {
        if (bannerTimer > 0) bannerTimer = Math.max(0, bannerTimer - dt);
        fanAngle += dt * 3.4;
        if (screenShakeTimer > 0) {
            screenShakeTimer = Math.max(0, screenShakeTimer - dt);
            if (screenShakeTimer <= 0) screenShakeIntensity = 0;
        }

        for (GymEquipment eq : equipmentList) {
            eq.update(dt);
        }

        player.update(dt, this);
        for (GymMember m : members) {
            m.update(dt, this);
        }

        Iterator<FloatingText> ftIt = floatingTexts.iterator();
        while (ftIt.hasNext()) {
            FloatingText ft = ftIt.next();
            ft.update(dt);
            if (!ft.isAlive()) ftIt.remove();
        }

        Iterator<Particle> pIt = particles.iterator();
        while (pIt.hasNext()) {
            Particle p = pIt.next();
            p.update(dt);
            if (!p.isAlive()) pIt.remove();
        }

        Iterator<AttackEffect> efIt = effects.iterator();
        while (efIt.hasNext()) {
            AttackEffect ef = efIt.next();
            ef.update(dt);
            if (!ef.isAlive()) efIt.remove();
        }

        // Keep locked target reference fresh
        GymMember closestEnemy = findNearestMember(player.getX(), player.getY(), 110.0, true);
        player.setLockedTarget(closestEnemy);
    }

    public void moveCharacterWithCollision(GymCharacter ch, double dx, double dy) {
        double r = 15.0;
        // Try X axis
        double nextX = Math.max(45, Math.min(width - 45, ch.getX() + dx));
        if (!collidesWithEquipment(nextX, ch.getY(), r, ch)) {
            ch.setPosition(nextX, ch.getY());
        }
        // Try Y axis
        double nextY = Math.max(45, Math.min(height - 45, ch.getY() + dy));
        if (!collidesWithEquipment(ch.getX(), nextY, r, ch)) {
            ch.setPosition(ch.getX(), nextY);
        }
    }

    private boolean collidesWithEquipment(double cx, double cy, double radius, GymCharacter ch) {
        Rectangle2D charBox = new Rectangle2D.Double(cx - radius, cy - radius, radius * 2, radius * 2);
        for (GymEquipment eq : equipmentList) {
            if (ch.getCurrentEquipment() == eq) continue;
            if (charBox.intersects(eq.getCollisionBounds())) {
                return true;
            }
        }
        return false;
    }

    public GymEquipment findNearestEquipment(double x, double y) {
        GymEquipment best = null;
        double bestDist = Double.MAX_VALUE;
        for (GymEquipment eq : equipmentList) {
            double d = Math.hypot(eq.getCenterX() - x, eq.getCenterY() - y);
            if (d <= eq.getInteractionRadius() && d < bestDist) {
                bestDist = d;
                best = eq;
            }
        }
        return best;
    }

    public GymMember findNearestMember(double x, double y, double maxRadius, boolean ignoreKO) {
        GymMember best = null;
        double bestDist = maxRadius;
        for (GymMember m : members) {
            if (ignoreKO && m.isKnockedOut()) continue;
            double d = Math.hypot(m.getX() - x, m.getY() - y);
            if (d < bestDist) {
                bestDist = d;
                best = m;
            }
        }
        return best;
    }

    public GymEquipment findAvailableEquipmentFor(EquipmentZone preferred, Random r) {
        List<GymEquipment> candidates = new ArrayList<>();
        for (GymEquipment eq : equipmentList) {
            if (!eq.isUtilityStation() && !eq.isOccupied() && eq.getZone() == preferred) {
                candidates.add(eq);
            }
        }
        if (candidates.isEmpty()) {
            for (GymEquipment eq : equipmentList) {
                if (!eq.isUtilityStation() && !eq.isOccupied()) {
                    candidates.add(eq);
                }
            }
        }
        return candidates.isEmpty() ? null : candidates.get(r.nextInt(candidates.size()));
    }

    public void resolveMeleeAttack(GymCharacter attacker, GymCharacter.AttackType type) {
        double range = switch (type) {
            case LIGHT_PUNCH -> 58.0;
            case HEAVY_STRIKE -> 66.0;
            case SPECIAL_SLAM -> 84.0;
        };

        double baseDmg = switch (type) {
            case LIGHT_PUNCH -> attacker.getStats().getPunchDamage();
            case HEAVY_STRIKE -> attacker.getStats().getHeavyStrikeDamage();
            case SPECIAL_SLAM -> attacker.getStats().getSpecialDamage();
        };

        boolean heavy = type != GymCharacter.AttackType.LIGHT_PUNCH;

        // Check Heavy Bag hits when swinging near a Heavy Bag!
        if (attacker instanceof Player) {
            for (GymEquipment eq : equipmentList) {
                if (eq instanceof HeavyBag) {
                    double d = Math.hypot(eq.getCenterX() - attacker.getX(), eq.getCenterY() - attacker.getY());
                    if (d <= range + 24) {
                        eq.triggerImpact(heavy ? 5.2 : 3.2);
                        spawnImpactSparks(eq.getCenterX(), eq.getCenterY(), 6);
                        attacker.getStats().addMuscleGain(MuscleGroup.COMBAT, heavy ? 0.30 : 0.18);
                        attacker.getStats().addPump(5.0);
                        SoundFX.playPunch();
                        spawnFloatingText(new FloatingText(eq.getCenterX(), eq.getY() - 10, "+COMBAT", new Color(255, 195, 75), 0.9, false));
                    }
                }
            }
        }

        List<GymCharacter> targets = new ArrayList<>();
        if (attacker instanceof Player) {
            targets.addAll(members);
        } else {
            targets.add(player);
        }

        boolean landedAny = false;
        for (GymCharacter target : targets) {
            if (target.isKnockedOut()) continue;
            double dx = target.getX() - attacker.getX();
            double dy = target.getY() - attacker.getY();
            double dist = Math.hypot(dx, dy);
            if (dist > range) continue;

            // Directional cone check (except 360-degree Special Slam)
            if (type != GymCharacter.AttackType.SPECIAL_SLAM && dist > 8.0) {
                double angleToTarget = Math.atan2(dy, dx);
                double diff = normalizeAngle(angleToTarget - attacker.getFacingAngle());
                if (Math.abs(diff) > Math.toRadians(78)) continue;
            }

            landedAny = true;
            boolean crit = rng.nextDouble() < attacker.getStats().getCritChance();
            double dmg = crit ? baseDmg * 1.55 : baseDmg;
            double dirX = dist > 1 ? dx / dist : Math.cos(attacker.getFacingAngle());
            double dirY = dist > 1 ? dy / dist : Math.sin(attacker.getFacingAngle());
            double kbForce = heavy ? 320.0 : 185.0;

            boolean wasHostile = target instanceof GymMember gm && gm.isHostile();
            double hpBefore = target.getStats().getHp();
            target.receiveDamage(dmg, attacker, dirX * kbForce, dirY * kbForce, heavy);
            double dealt = Math.max(1, hpBefore - target.getStats().getHp());

            spawnImpactSparks(target.getX(), target.getY(), crit || heavy ? 12 : 7);
            String dmgLabel = (crit ? "CRIT! -" : "-") + (int) Math.round(dealt);
            Color dmgColor = crit ? new Color(255, 224, 64) : (target.isBlocking() ? new Color(130, 200, 255) : new Color(255, 86, 86));
            spawnFloatingText(new FloatingText(target.getX(), target.getY() - 28, dmgLabel, dmgColor, 0.9, crit || heavy));

            if (target.isBlocking()) {
                SoundFX.playBlock();
            } else if (heavy) {
                SoundFX.playHeavyHit();
                triggerScreenShake(6.5, 0.16);
            } else {
                SoundFX.playPunch();
                triggerScreenShake(3.0, 0.09);
            }

            if (attacker instanceof Player p) {
                p.getStats().addPump(crit ? 15 : 9);
                p.getStats().addMuscleGain(MuscleGroup.COMBAT, 0.22);

                if (target instanceof GymMember gm) {
                    if (!wasHostile && !gm.isFormalSpar() && gm != bouncer) {
                        unprovokedAssaults++;
                        if (unprovokedAssaults >= 2 && !bouncer.isHostile() && !bouncer.isKnockedOut()) {
                            bouncer.startFight(p, false);
                            notifyBanner("Bouncer Tank spotted you picking fights! Defend yourself or knock him out!");
                        }
                    }

                    if (gm.isKnockedOut()) {
                        onMemberKnockedOutByPlayer(gm);
                    }
                }
            }
        }

        if (landedAny && type == GymCharacter.AttackType.SPECIAL_SLAM) {
            triggerScreenShake(10.0, 0.25);
        }
    }

    private void onMemberKnockedOutByPlayer(GymMember gm) {
        SoundFX.playBell();
        player.getStats().incrementKnockouts();
        int cashReward = (int) (18 + gm.getPowerRating() * 1.6);
        int xpReward = (int) (35 + gm.getPowerRating() * 2.5);
        int respectReward = gm.isFormalSpar() ? 15 : 6;

        player.getStats().addCash(cashReward);
        player.getStats().addRespect(respectReward);
        boolean leveled = player.getStats().addXp(xpReward);

        if (gm == bouncer) {
            unprovokedAssaults = 0;
            notifyBanner("INCREDIBLE! You knocked out Bouncer Tank! +$" + cashReward + " and +" + respectReward + " Respect!");
        } else {
            notifyBanner("KNOCKOUT! Defeated " + gm.getName() + "! +$" + cashReward + "  +" + xpReward + " XP");
        }

        spawnFloatingText(new FloatingText(gm.getX(), gm.getY() - 42, "K.O.! +$" + cashReward, new Color(255, 215, 70), 1.6, true));
        if (leveled) {
            SoundFX.playLevelUp();
            spawnFloatingText(new FloatingText(player.getX(), player.getY() - 48, "LEVEL UP! LV." + player.getStats().getLevel(), new Color(90, 255, 175), 2.0, true));
        }

        String questMsg = questManager.onKnockout(player);
        if (questMsg != null) {
            notifyBanner(questMsg);
        }
    }

    private double normalizeAngle(double a) {
        while (a > Math.PI) a -= Math.PI * 2;
        while (a < -Math.PI) a += Math.PI * 2;
        return a;
    }

    public void render(Graphics2D g2, double camX, double camY, int viewW, int viewH) {
        Graphics2D wg = (Graphics2D) g2.create();
        wg.translate(-camX, -camY);

        renderFloorAndZones(wg);

        GymEquipment highlightedEq = player.isExercising() ? null : findNearestEquipment(player.getX(), player.getY());
        for (GymEquipment eq : equipmentList) {
            eq.render(wg, eq == highlightedEq);
        }

        // Render characters sorted by Y for crisp 2.5D overlap
        List<GymCharacter> drawOrder = new ArrayList<>(members.size() + 1);
        drawOrder.addAll(members);
        drawOrder.add(player);
        drawOrder.sort((a, b) -> Double.compare(a.getY(), b.getY()));

        for (GymCharacter ch : drawOrder) {
            boolean targeted = (ch == player.getLockedTarget());
            ch.render(wg, true, targeted);
        }

        for (AttackEffect ef : effects) {
            ef.render(wg);
        }
        for (Particle p : particles) {
            p.render(wg);
        }
        for (FloatingText ft : floatingTexts) {
            ft.render(wg);
        }

        renderCeilingFans(wg);

        wg.dispose();
    }

    private void renderFloorAndZones(Graphics2D g2) {
        // Base dark gym rubber floor
        g2.setColor(new Color(26, 29, 36));
        g2.fillRect(0, 0, width, height);

        // Subtle rubber tile grid
        g2.setColor(new Color(33, 37, 46));
        for (int gx = 0; gx < width; gx += 60) {
            g2.drawLine(gx, 0, gx, height);
        }
        for (int gy = 0; gy < height; gy += 60) {
            g2.drawLine(0, gy, width, gy);
        }

        // Zone Pads
        drawZonePad(g2, 45, 45, 575, 485, EquipmentZone.FREE_WEIGHTS);
        drawZonePad(g2, 650, 45, 1105, 485, EquipmentZone.MACHINES);
        drawZonePad(g2, 45, 570, 575, 545, EquipmentZone.CARDIO);
        drawZonePad(g2, 650, 570, 520, 545, EquipmentZone.RECOVERY);
        drawZonePad(g2, 1200, 570, 555, 545, EquipmentZone.COMBAT);

        // Boxing Ring inside Combat Zone
        int rx = boxingRingBounds.x;
        int ry = boxingRingBounds.y;
        int rw = boxingRingBounds.width;
        int rh = boxingRingBounds.height;
        g2.setColor(new Color(36, 62, 108));
        g2.fillRoundRect(rx, ry, rw, rh, 12, 12);
        g2.setColor(new Color(220, 58, 58));
        g2.setStroke(new BasicStroke(5f));
        g2.drawRoundRect(rx + 6, ry + 6, rw - 12, rh - 12, 10, 10);
        g2.setColor(new Color(235, 235, 242));
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawRoundRect(rx + 14, ry + 14, rw - 28, rh - 28, 8, 8);

        // Ring center logo
        g2.setColor(new Color(255, 255, 255, 45));
        g2.drawOval(rx + rw / 2 - 55, ry + rh / 2 - 55, 110, 110);
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        g2.drawString("SPARRING RING", rx + rw / 2 - 64, ry + rh / 2 + 6);

        // Motivational wall banners along the top wall
        drawWallBanner(g2, 220, 28, "NO PAIN, NO GAIN");
        drawWallBanner(g2, 850, 28, "IRON TITAN GYM");
        drawWallBanner(g2, 1460, 28, "EARN YOUR RESPECT");

        // Outer Gym Walls
        g2.setColor(new Color(14, 16, 20));
        g2.setStroke(new BasicStroke(18f));
        g2.drawRect(10, 10, width - 20, height - 20);
        g2.setColor(new Color(235, 180, 48));
        g2.setStroke(new BasicStroke(3f));
        g2.drawRect(22, 22, width - 44, height - 44);
    }

    private void drawWallBanner(Graphics2D g2, int x, int y, String text) {
        g2.setColor(new Color(185, 42, 46));
        g2.fillRoundRect(x, y, 190, 22, 6, 6);
        g2.setColor(new Color(255, 218, 86));
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        int tw = g2.getFontMetrics().stringWidth(text);
        g2.drawString(text, x + (190 - tw) / 2, y + 15);
    }

    private void renderCeilingFans(Graphics2D g2) {
        int[][] spots = {{340, 280}, {1120, 280}, {340, 860}, {1420, 840}};
        for (int[] s : spots) {
            g2.setColor(new Color(0, 0, 0, 34));
            for (int b = 0; b < 4; b++) {
                double a = fanAngle + b * (Math.PI / 2.0);
                int bx = (int) (s[0] + Math.cos(a) * 58);
                int by = (int) (s[1] + Math.sin(a) * 58);
                g2.setStroke(new BasicStroke(8f));
                g2.drawLine(s[0], s[1], bx, by);
            }
        }
    }

    private void drawZonePad(Graphics2D g2, int x, int y, int w, int h, EquipmentZone zone) {
        g2.setColor(zone.getFloorAccent());
        g2.fillRoundRect(x, y, w, h, 18, 18);
        g2.setColor(new Color(255, 255, 255, 26));
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(x, y, w, h, 18, 18);

        g2.setFont(new Font("SansSerif", Font.BOLD, 14));
        g2.setColor(new Color(255, 255, 255, 115));
        g2.drawString(zone.getTitle().toUpperCase(), x + 18, y + 26);
    }
}
