package com.unstablebots;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.*;

/** Spawns Carpet fake players (through Carpet's own /player command) and runs their brains. */
public final class BotManager {
    private record SpawnReq(String name, Team team, String owner, double dx, double dz) { }

    private static final Map<UUID, Team> PLAYER_TEAMS = new HashMap<>();
    private static final Map<String, Bot> BOTS = new LinkedHashMap<>();
    private static final Deque<SpawnReq> QUEUE = new ArrayDeque<>();
    private static final Random RNG = new Random();
    private static int counter = 0;
    private static boolean teamsReady = false;

    private BotManager() { }

    public static void cmd(MinecraftServer s, String command) {
        s.getCommandManager().executeWithPrefix(s.getCommandSource(), command);
    }

    public static Team teamOf(ServerPlayerEntity p) {
        Bot b = BOTS.get(p.getName().getString());
        if (b != null) return b.team;
        return PLAYER_TEAMS.getOrDefault(p.getUuid(), Team.NONE);
    }

    private static void ensureTeams(MinecraftServer s) {
        if (teamsReady) return;
        teamsReady = true;
        String[][] defs = {{"ub_null", "dark_gray"}, {"ub_law", "blue"}, {"ub_clowpierce", "red"}};
        for (String[] d : defs) {
            cmd(s, "team add " + d[0]);
            cmd(s, "team modify " + d[0] + " color " + d[1]);
            cmd(s, "team modify " + d[0] + " friendlyFire false");
        }
    }

    public static void setPlayerTeam(MinecraftServer s, ServerPlayerEntity p, Team t) {
        ensureTeams(s);
        String name = p.getName().getString();
        cmd(s, "team leave " + name);
        if (t == Team.NONE) {
            PLAYER_TEAMS.remove(p.getUuid());
        } else {
            PLAYER_TEAMS.put(p.getUuid(), t);
            cmd(s, "team join " + t.scoreboardId + " " + name);
        }
    }

    public static void enqueueSpawn(ServerPlayerEntity owner, Team team, int count) {
        String ownerName = owner.getName().getString();
        for (int i = 0; i < count; i++) {
            String name = team.namePrefix + (++counter);
            double ang = RNG.nextDouble() * Math.PI * 2;
            double r = 4 + RNG.nextDouble() * 5;
            QUEUE.add(new SpawnReq(name, team, ownerName, Math.cos(ang) * r, Math.sin(ang) * r));
        }
    }

    public static int clearAll(MinecraftServer s) {
        QUEUE.clear();
        int n = 0;
        for (String name : new ArrayList<>(BOTS.keySet())) {
            cmd(s, "player " + name + " kill");
            n++;
        }
        BOTS.clear();
        return n;
    }

    public static void reset() {
        BOTS.clear();
        QUEUE.clear();
        PLAYER_TEAMS.clear();
        teamsReady = false;
    }

    public static void tick(MinecraftServer server) {
        if (BOTS.isEmpty() && QUEUE.isEmpty()) return;
        ensureTeams(server);

        // Spawn at most 2 per tick so a big batch does not freeze the server.
        for (int i = 0; i < 2 && !QUEUE.isEmpty(); i++) {
            SpawnReq r = QUEUE.poll();
            // execute as/at the owner so Carpet uses the owner's dimension and position
            cmd(server, "execute as " + r.owner() + " at @s run player " + r.name()
                    + " spawn at ~" + String.format(Locale.ROOT, "%.2f", r.dx()) + " ~ ~"
                    + String.format(Locale.ROOT, "%.2f", r.dz()) + " in survival");
            BOTS.put(r.name(), new Bot(r.name(), r.team()));
        }

        List<ServerPlayerEntity> all = server.getPlayerManager().getPlayerList();
        Iterator<Map.Entry<String, Bot>> it = BOTS.entrySet().iterator();
        while (it.hasNext()) {
            Bot bot = it.next().getValue();
            ServerPlayerEntity p = server.getPlayerManager().getPlayer(bot.name);
            if (p == null) {
                if (bot.ready || ++bot.waiting > 200) it.remove(); // died / left / never spawned
                continue;
            }
            if (!bot.ready) {
                bot.ready = true;
                cmd(server, "team join " + bot.team.scoreboardId + " " + bot.name);
                bot.giveKit(server);
                continue;
            }
            bot.tick(server, p, all);
        }
    }
}
