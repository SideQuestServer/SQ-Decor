package com.sqdecor.client;

import com.mojang.brigadier.CommandDispatcher;
import com.sqdecor.block.entity.LedBlockEntity;
import com.sqdecor.client.render.ChunkExtras;
import com.sqdecor.client.render.Occlusion;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class PerfProbe {
    private PerfProbe() {}

    private static final int TICKS = 100;

    public static boolean on;
    public static int drawn, idle, hidden, hot, wireBuilds, wiresOutside, shelfItems, shelfFar;

    public static final int GLOW = 0, CONE = 1, BEACON = 2, STRIP = 3, BULB = 4, SHELF = 5, CHAIN = 6,
            MARQUEE = 7, SIGN = 8, MONITOR = 9, TAPE = 10, RACK = 11;
    private static final long[] NANOS = new long[12];

    public static long clock() {
        return on ? System.nanoTime() : 0;
    }

    public static void add(int kind, long start) {
        if (on && start != 0) NANOS[kind] += System.nanoTime() - start;
    }
    private static int ticksLeft, frames, rebuildsAtStart, occlusionTests, occlusionSkipped, outsideView;

    public static void register(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("sqdecorperf").executes(ctx -> {
            start();
            return 1;
        }));
    }

    private static void start() {
        drawn = idle = hidden = hot = frames = wireBuilds = wiresOutside = shelfItems = shelfFar = 0;
        java.util.Arrays.fill(NANOS, 0);
        occlusionTests = occlusionSkipped = outsideView = 0;
        rebuildsAtStart = LedBlockEntity.clientRebuilds;
        ticksLeft = TICKS;
        on = true;
        say(Component.translatable("message.sqdecor.perf.start"));
    }

    public static void onFrame(RenderLevelStageEvent event) {
        if (!on || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        frames++;
        occlusionTests += Occlusion.lastTests;
        occlusionSkipped += Occlusion.lastSkipped;
        outsideView += Occlusion.lastOutside;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        if (!on || --ticksLeft > 0) return;
        on = false;
        int f = Math.max(1, frames);
        float seconds = TICKS / 20f;
        say(Component.translatable("message.sqdecor.perf.leds", drawn / f, idle / f, hidden / f, hot / f));
        say(Component.translatable("message.sqdecor.perf.chunks",
                String.format(java.util.Locale.ROOT, "%.1f", (LedBlockEntity.clientRebuilds - rebuildsAtStart) / seconds),
                ChunkExtras.chainsInMesh(), ChunkExtras.tapesInMesh(), ChunkExtras.notInMesh()));
        say(Component.translatable("message.sqdecor.perf.culling", occlusionTests / f, occlusionSkipped / f,
                (outsideView + wiresOutside) / f, String.format(java.util.Locale.ROOT, "%.1f", wireBuilds / seconds)));
        long total = 0;
        Object[] args = new Object[NANOS.length + 3];
        for (int i = 0; i < NANOS.length; i++) {
            total += NANOS[i];
            args[i + 1] = ms(NANOS[i], f);
        }
        args[0] = ms(total, f);
        args[NANOS.length + 1] = shelfItems / f;
        args[NANOS.length + 2] = shelfFar / f;
        say(Component.translatable("message.sqdecor.perf.time", args));
    }

    private static String ms(long nanos, int frames) {
        return String.format(java.util.Locale.ROOT, "%.2f", nanos / 1e6 / frames);
    }

    private static void say(Component message) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(message, false);
    }
}
