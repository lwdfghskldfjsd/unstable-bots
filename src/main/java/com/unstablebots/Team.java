package com.unstablebots;

public enum Team {
    NONE("No Team", "", ""),
    NULL("Null", "Null_", "ub_null"),
    LAW("LAW", "LAW_", "ub_law"),
    CLOWPIERCE("Clowpierce", "Clow_", "ub_clowpierce");

    public final String display;
    public final String namePrefix;
    public final String scoreboardId;

    Team(String display, String namePrefix, String scoreboardId) {
        this.display = display;
        this.namePrefix = namePrefix;
        this.scoreboardId = scoreboardId;
    }

    public Team next() {
        Team[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public static Team fromId(int id) {
        Team[] v = values();
        return (id < 0 || id >= v.length) ? NONE : v[id];
    }
}
