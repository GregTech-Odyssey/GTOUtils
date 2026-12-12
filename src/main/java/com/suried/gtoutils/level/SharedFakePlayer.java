package com.suried.gtoutils.level;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;

import com.mojang.authlib.GameProfile;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * 全服共用的单个假玩家实例，不经过 WeakReference 或按维度静态表。功能：
 * <ul>
 * <li>{@link #get}：取共享假玩家并切换到目标维度（同步更新 {@code level} 与 {@code gameMode}），首次调用时创建并配独立空连接，避免污染 Forge 静态 {@code DUMMY_CONNECTION}</li>
 * <li>{@link #clear}：停服时显式清空引用，由 GTOUtils 在 {@code ServerStoppedEvent} 自动调用</li>
 * <li>{@link #clearIfLevel}：当前绑定维度卸载时清空引用，由 GTOUtils 在 {@code LevelEvent.Unload} 自动调用</li>
 * <li>{@link #getBlockReach} 返回 {@code 4.5}，{@link #openMenu} 返回空；仅在服务端主线程调用，调用方不得长期缓存返回的实例</li>
 * </ul>
 */
public final class SharedFakePlayer extends FakePlayer {

    public static final GameProfile PROFILE = new GameProfile(
            UUID.fromString("8f9b7c4a-5e2d-4b1a-9c3e-6d8f0a2b4c6e"), "[GTO]");
    private static final Component DISPLAY_NAME = Component.literal("[GTO]");

    private static @Nullable SharedFakePlayer instance;

    private SharedFakePlayer(ServerLevel level) {
        super(level, PROFILE);
        this.connection = new NetHandler(level.getServer(), this);
    }

    public static SharedFakePlayer get(ServerLevel level) {
        SharedFakePlayer player = instance;
        if (player == null) {
            player = new SharedFakePlayer(level);
            instance = player;
        } else if (player.level() != level) {
            player.setServerLevel(level);
        }
        return player;
    }

    public static void clear() {
        instance = null;
    }

    public static void clearIfLevel(Level level) {
        SharedFakePlayer player = instance;
        if (player != null && player.level() == level) instance = null;
    }

    @Override
    public double getBlockReach() {
        return 4.5;
    }

    @Override
    public OptionalInt openMenu(@Nullable MenuProvider container) {
        return OptionalInt.empty();
    }

    @Override
    public Component getDisplayName() {
        return DISPLAY_NAME;
    }

    private static final class NetHandler extends ServerGamePacketListenerImpl {

        NetHandler(MinecraftServer server, ServerPlayer player) {
            super(server, new Connection(PacketFlow.CLIENTBOUND), player);
        }

        @Override
        public void send(Packet<?> packet) {}

        @Override
        public void send(Packet<?> packet, @Nullable PacketSendListener listener) {}
    }
}
