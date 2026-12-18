package com.zimberkik.qol;

import net.minecraft.advancements.Advancement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

/**
 * Сброс ачивки "How Did We Get Here?".
 * Клавиша -> снимает её у игрока, можно заработать заново.
 */
@Mod.EventBusSubscriber(modid = QoLMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ResetAchievement {

    public static final KeyBinding KEY = new KeyBinding(
            "key.qol.reset_achievement",
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.qol"
    );

    /** внутренние ID ачивки в разных версиях */
    private static final String[] TARGETS = { "all_effects", "how_did_we_get_here" };

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();

        while (KEY.consumeClick()) {
            if (mc.player == null) continue;
            MinecraftServer server = mc.getSingleplayerServer();
            if (server == null) continue;

            UUID id = mc.player.getUUID();
            server.execute(() -> reset(server, id));
        }
    }

    private static void reset(MinecraftServer server, UUID id) {
        ServerPlayerEntity sp = server.getPlayerList().getPlayer(id);
        if (sp == null) return;

        for (Advancement a : server.getAdvancements().getAllAdvancements()) {
            if (!isTarget(a.getId().getPath())) continue;

            for (String criterion : a.getCriteria().keySet()) {
                sp.getAdvancements().revoke(a, criterion);
            }

            sp.displayClientMessage(new StringTextComponent(
                    TextFormatting.GREEN + "[QoL] Ачивка сброшена: " + a.getId()), false);
            System.out.println("[QoL] Revoked advancement " + a.getId());
            return;
        }

        sp.displayClientMessage(new StringTextComponent(
                TextFormatting.RED + "[QoL] Ачивка не найдена"), false);
    }

    private static boolean isTarget(String path) {
        for (String t : TARGETS) {
            if (t.equals(path)) return true;
        }
        return false;
    }
}
