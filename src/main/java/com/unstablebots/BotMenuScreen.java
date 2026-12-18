package com.unstablebots;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class BotMenuScreen extends Screen {
    private static Team myTeam = Team.NONE;
    private static Team spawnTeam = Team.NULL;
    private static String countText = "5";

    private ButtonWidget myTeamBtn;
    private final ButtonWidget[] spawnBtns = new ButtonWidget[3];
    private final Team[] spawnTeams = {Team.NULL, Team.LAW, Team.CLOWPIERCE};
    private TextFieldWidget countField;

    public BotMenuScreen() {
        super(Text.literal("Unstable Bots"));
    }

    private Text myTeamLabel() {
        return Text.literal("Your team: " + myTeam.display + "  (click to change)");
    }

    private Text spawnLabel(Team t) {
        return Text.literal(spawnTeam == t ? "> " + t.display + " <" : t.display);
    }

    private void send(String action, int team, int count) {
        ClientPlayNetworking.send(new ActionPayload(action, team, count));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 2 - 85;

        myTeamBtn = addDrawableChild(ButtonWidget.builder(myTeamLabel(), b -> {
            myTeam = myTeam.next();
            send("set_team", myTeam.ordinal(), 0);
            b.setMessage(myTeamLabel());
        }).dimensions(cx - 110, y, 220, 20).build());

        y += 45; // gap for the "Spawn which team" caption
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            spawnBtns[i] = addDrawableChild(ButtonWidget.builder(spawnLabel(spawnTeams[i]), b -> {
                spawnTeam = spawnTeams[idx];
                for (int j = 0; j < 3; j++) spawnBtns[j].setMessage(spawnLabel(spawnTeams[j]));
            }).dimensions(cx - 110 + i * 75, y, 70, 20).build());
        }

        y += 30;
        countField = new TextFieldWidget(this.textRenderer, cx - 30, y, 60, 20, Text.literal("Amount"));
        countField.setMaxLength(2);
        countField.setTextPredicate(s -> s.matches("\\d{0,2}"));
        countField.setText(countText);
        addDrawableChild(countField);

        y += 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("Spawn"), b -> {
            countText = countField.getText();
            int n;
            try {
                n = Integer.parseInt(countText);
            } catch (NumberFormatException e) {
                n = 1;
            }
            send("spawn", spawnTeam.ordinal(), n);
        }).dimensions(cx - 110, y, 108, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Remove all bots"), b -> send("clear", 0, 0))
                .dimensions(cx + 2, y, 108, 20).build());

        y += 28;
        addDrawableChild(ButtonWidget.builder(Text.literal("Close"), b -> close())
                .dimensions(cx - 50, y, 100, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        int top = this.height / 2 - 85;
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, top - 25, 0xFFFFFFFF);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Bots to spawn - pick a team:"), cx, top + 30, 0xFFAAAAAA);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal("How many:"), cx - 60, top + 80, 0xFFAAAAAA);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
