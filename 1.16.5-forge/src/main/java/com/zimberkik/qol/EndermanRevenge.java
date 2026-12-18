package com.zimberkik.qol;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EndermanEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Мститель. Любой эндермен, который ударил игрока, дохнет на месте.
 * Работает в одиночной игре (там клиент = сервер в одном процессе).
 */
@Mod.EventBusSubscriber(modid = QoLMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class EndermanRevenge {

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntityLiving() instanceof PlayerEntity)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) return;   // только одиночная игра

        Entity src = event.getSource().getEntity();
        if (!(src instanceof EndermanEntity)) return;

        EndermanEntity enderman = (EndermanEntity) src;
        if (!enderman.isAlive()) return;

        enderman.kill();
        System.out.println("[QoL] Enderman hit the player -> killed");
    }
}
