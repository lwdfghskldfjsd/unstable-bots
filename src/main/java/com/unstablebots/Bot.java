package com.unstablebots;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;

import java.util.List;
import java.util.Random;

/** One bot's brain. Movement goes through Carpet's /player command, combat uses vanilla player API. */
public class Bot {
    private static final Random RNG = new Random();

    public final String name;
    public final Team team;
    public boolean ready = false;
    public int waiting = 0;

    private int age = 0;
    private int totems = 8;
    private int curFwd = 99, curStr = 99;
    private boolean curSprint = false;
    private int curSlot = 1;
    private int strafeDir = 1, strafeTimer = 0;
    private int eating = 0, eatCooldown = 0;
    private int jumpCooldown = 0, critWait = 0;

    public Bot(String name, Team team) {
        this.name = name;
        this.team = team;
    }

    private void cmd(MinecraftServer s, String c) {
        BotManager.cmd(s, c);
    }

    // ---------- kit ----------
    public void giveKit(MinecraftServer s) {
        String prot = "[enchantments={protection:4,unbreaking:3,mending:1";
        String base = "item replace entity " + name + " ";
        cmd(s, base + "armor.head with netherite_helmet" + prot + ",respiration:3,aqua_affinity:1}]");
        cmd(s, base + "armor.chest with netherite_chestplate" + prot + "}]");
        cmd(s, base + "armor.legs with netherite_leggings" + prot + ",swift_sneak:3}]");
        cmd(s, base + "armor.feet with netherite_boots" + prot + ",feather_falling:4,depth_strider:3}]");
        cmd(s, base + "hotbar.0 with netherite_sword[enchantments={sharpness:5,fire_aspect:2,sweeping_edge:3,looting:3,unbreaking:3,mending:1}]");
        cmd(s, base + "hotbar.1 with netherite_axe[enchantments={sharpness:5,efficiency:5,unbreaking:3,mending:1}]");
        cmd(s, base + "hotbar.2 with enchanted_golden_apple 64");
        cmd(s, base + "weapon.offhand with totem_of_undying");
        cmd(s, "player " + name + " hotbar 1");
        curSlot = 1;
        totems = 8;
    }

    private void select(MinecraftServer s, int slot) {
        if (slot != curSlot) {
            cmd(s, "player " + name + " hotbar " + slot);
            curSlot = slot;
        }
    }

    // ---------- movement ----------
    private void setMove(MinecraftServer s, int fwd, int str, boolean sprint) {
        if (eating > 0) return;
        if (fwd == curFwd && str == curStr && sprint == curSprint) return;
        cmd(s, "player " + name + " stop");
        if (fwd > 0) cmd(s, "player " + name + " move forward");
        else if (fwd < 0) cmd(s, "player " + name + " move backward");
        if (str > 0) cmd(s, "player " + name + " move left");
        else if (str < 0) cmd(s, "player " + name + " move right");
        if (sprint && fwd > 0) cmd(s, "player " + name + " sprint");
        curFwd = fwd;
        curStr = str;
        curSprint = sprint;
    }

    // ---------- targeting ----------
    private ServerPlayerEntity findTarget(ServerPlayerEntity bot, List<ServerPlayerEntity> all) {
        ServerPlayerEntity best = null;
        double bestD = 48 * 48;
        for (ServerPlayerEntity p : all) {
            if (p == bot || p.isDead() || p.isSpectator() || p.isCreative()) continue;
            if (BotManager.teamOf(p) == team) continue; // same team = friend
            double d = bot.squaredDistanceTo(p);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    // ---------- main loop ----------
    public void tick(MinecraftServer s, ServerPlayerEntity bot, List<ServerPlayerEntity> all) {
        age++;
        if (bot.isDead()) return;
        if (jumpCooldown > 0) jumpCooldown--;
        if (eatCooldown > 0) eatCooldown--;

        // totem re-supply
        if (age % 5 == 0 && totems > 0 && bot.getOffHandStack().isEmpty()) {
            totems--;
            cmd(s, "item replace entity " + name + " weapon.offhand with totem_of_undying");
        }
        // full kit refresh (durability, apples) when calm and healthy
        if (age % 2400 == 0 && eating == 0 && bot.getHealth() >= bot.getMaxHealth() - 2) giveKit(s);

        if (eating > 0 && --eating == 0) {
            cmd(s, "player " + name + " stop");
            curFwd = 99;
            select(s, 1);
        }

        ServerPlayerEntity t = findTarget(bot, all);
        if (t == null) {
            setMove(s, 0, 0, false);
            return;
        }

        // --- aim (instant, centered on body) ---
        double dx = t.getX() - bot.getX();
        double dy = (t.getY() + t.getHeight() * 0.6) - bot.getEyeY();
        double dz = t.getZ() - bot.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx))) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        bot.setYaw(yaw);
        bot.setPitch(pitch);
        bot.setHeadYaw(yaw);
        bot.setBodyYaw(yaw);

        float dist = bot.distanceTo(t);

        // --- healing ---
        if (eating == 0 && eatCooldown == 0 && bot.getHealth() <= 10 && (dist > 5 || bot.getHealth() <= 6)) {
            select(s, 3);
            cmd(s, "player " + name + " use continuous");
            eating = 36;
            eatCooldown = 80;
            return;
        }

        // --- weapon choice: axe breaks shields ---
        if (eating == 0) select(s, t.isBlocking() ? 2 : 1);

        // --- strafing pattern ---
        if (--strafeTimer <= 0) {
            strafeDir = RNG.nextBoolean() ? 1 : -1;
            strafeTimer = 10 + RNG.nextInt(20);
        }

        float prog = bot.getAttackCooldownProgress(0.5f);
        int fwd;
        int str = 0;
        if (dist > 3.4f) {
            fwd = 1;
        } else if (dist < 1.6f) {
            fwd = -1;
            str = strafeDir;
        } else {
            // in range: close in only when the swing is charged, back off while recharging (spacing / w-tap)
            fwd = prog >= 0.9f ? 1 : (prog < 0.4f ? -1 : 0);
            str = strafeDir;
        }
        setMove(s, fwd, str, fwd > 0);

        // jump over obstacles while chasing
        if (fwd > 0 && bot.horizontalCollision && bot.isOnGround() && jumpCooldown == 0) {
            cmd(s, "player " + name + " jump");
            jumpCooldown = 10;
        }

        // --- attack with critical hits ---
        if (eating == 0 && dist <= 3.3f && prog >= 0.98f) {
            boolean air = !bot.isOnGround();
            boolean falling = air && bot.fallDistance > 0 && bot.getVelocity().y < 0;
            boolean shield = t.isBlocking();
            if (falling || shield || critWait >= 14) {
                bot.setSprinting(true);
                bot.attack(t);
                bot.swingHand(Hand.MAIN_HAND);
                critWait = 0;
            } else {
                critWait++;
                if (!air && jumpCooldown == 0) {
                    cmd(s, "player " + name + " jump");
                    jumpCooldown = 12;
                }
            }
        } else if (prog < 0.5f) {
            critWait = 0;
        }
    }
}
