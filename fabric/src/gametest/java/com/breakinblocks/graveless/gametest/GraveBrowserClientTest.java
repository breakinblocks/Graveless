package com.breakinblocks.graveless.gametest;

import com.breakinblocks.graveless.client.GhostClientManager;
import com.breakinblocks.graveless.client.gui.GraveBrowserScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public class GraveBrowserClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> client.options.improvedTransparency().set(true));
        try (var world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamerule minecraft:immediate_respawn true");
            server.runCommand("gamerule minecraft:keep_inventory false");
            server.runCommand("give @p minecraft:diamond");
            server.runCommand("kill @p");
            context.waitFor(client -> client.player != null && client.player.isAlive() && !GhostClientManager.isEmpty());

            var pos = context.computeOnClient(client -> GhostClientManager.all().iterator().next().pos());
            server.runCommand("execute positioned %d %d %d run tp @p ~ ~ ~-6 0 0"
                    .formatted(pos.getX(), pos.getY(), pos.getZ()));
            context.waitFor(client -> client.player != null && client.player.getZ() < pos.getZ() - 5);
            world.getConnection().waitForChunksRender();
            context.takeScreenshot("grave-ghost");

            server.runCommand("execute as @p run graveless");
            context.waitForScreen(GraveBrowserScreen.class);
            world.getConnection().waitForServerboundPackets();
            world.getConnection().waitForClientboundPackets();
            context.takeScreenshot("grave-browser");
        }
    }
}
