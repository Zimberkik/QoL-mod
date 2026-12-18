package com.zimberkik.qol;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.projectile.PotionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.Effect;
import net.minecraft.potion.EffectInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * "Все эффекты" — ровно те 27, что нужны для ачивки How Did We Get Here?
 *
 * Клавиша -> зелье в инвентарь. Бросаешь -> зона 2x2 с частицами
 * зачарования. Зашёл -> получил все эффекты на 20 секунд.
 */
@Mod.EventBusSubscriber(modid = QoLMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class AllEffects {

    public static final KeyBinding KEY = new KeyBinding(
            "key.qol.alleffects",
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.qol"
    );

    private static final String TAG = "QoLEffects";
    private static final int ZONE_TICKS = 400;    // зона живёт 20 сек
    private static final int EFFECT_TICKS = 400;  // эффекты тоже 20 сек
    private static final int PARTICLES = 10;      // частиц за тик

    /** ровно то, что требует ачивка. Luck/Unluck и мгновенные — НЕ нужны */
    private static final String[] NEEDED = {
            "absorption", "bad_omen", "blindness", "conduit_power", "dolphins_grace",
            "fire_resistance", "glowing", "haste", "health_boost", "hero_of_the_village",
            "hunger", "invisibility", "jump_boost", "levitation", "mining_fatigue",
            "nausea", "night_vision", "poison", "regeneration", "resistance",
            "slow_falling", "slowness", "speed", "strength", "water_breathing",
            "weakness", "wither"
    };

    private static List<Effect> cached = null;
    private static final List<Zone> ZONES = new ArrayList<>();

    // ---------- выдача зелья ----------

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();

        while (KEY.consumeClick()) {
            if (mc.player == null) continue;
            MinecraftServer server = mc.getSingleplayerServer();
            if (server == null) continue;

            UUID id = mc.player.getUUID();
            server.execute(() -> give(server, id));
        }
    }

    private static void give(MinecraftServer server, UUID id) {
        ServerPlayerEntity sp = server.getPlayerList().getPlayer(id);
        if (sp == null) return;

        ItemStack stack = new ItemStack(Items.SPLASH_POTION);
        CompoundNBT tag = stack.getOrCreateTag();
        tag.putString("Potion", "minecraft:water");
        tag.putBoolean(TAG, true);
        stack.setHoverName(new StringTextComponent(
                TextFormatting.LIGHT_PURPLE + "" + TextFormatting.BOLD + "Все эффекты"));

        sp.inventory.add(stack);
        System.out.println("[QoL] All-effects potion given");
    }

    // ---------- попадание зелья ----------

    @SubscribeEvent
    public static void onImpact(ProjectileImpactEvent event) {
        Entity proj = event.getEntity();
        if (!(proj instanceof PotionEntity)) return;
        if (proj.level == null || proj.level.isClientSide) return;

        ItemStack st = ((PotionEntity) proj).getItem();
        if (st.isEmpty() || st.getTag() == null || !st.getTag().getBoolean(TAG)) return;

        Vector3d pos = proj.position();
        RayTraceResult rtr = event.getRayTraceResult();
        if (rtr instanceof BlockRayTraceResult) {
            BlockPos bp = ((BlockRayTraceResult) rtr).getBlockPos();
            pos = new Vector3d(bp.getX() + 0.5D, bp.getY() + 1.0D, bp.getZ() + 0.5D);
        }

        if (proj.level instanceof ServerWorld) {
            ZONES.add(new Zone((ServerWorld) proj.level, pos.x, pos.y, pos.z, ZONE_TICKS));
            System.out.println("[QoL] Effect zone spawned at " + pos);
        }
    }

    // ---------- жизнь зоны ----------

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (ZONES.isEmpty()) return;

        Iterator<Zone> it = ZONES.iterator();
        while (it.hasNext()) {
            Zone z = it.next();
            if (--z.ticks <= 0) { it.remove(); continue; }

            z.world.sendParticles(net.minecraft.particles.ParticleTypes.ENCHANT,
                    z.x, z.y + 0.3D, z.z, PARTICLES, 1.0D, 1.0D, 1.0D, 0.5D);

            AxisAlignedBB box = new AxisAlignedBB(
                    z.x - 1.0D, z.y - 1.5D, z.z - 1.0D,
                    z.x + 1.0D, z.y + 2.5D, z.z + 1.0D);

            for (PlayerEntity p : z.world.getEntitiesOfClass(PlayerEntity.class, box)) {
                for (Effect e : needed()) {
                    p.addEffect(new EffectInstance(e, EFFECT_TICKS, 0));
                }
            }
        }
    }

    private static List<Effect> needed() {
        if (cached != null) return cached;
        List<Effect> list = new ArrayList<>();
        for (String name : NEEDED) {
            Effect e = ForgeRegistries.POTIONS.getValue(new ResourceLocation("minecraft:" + name));
            if (e != null) list.add(e);
        }
        cached = list;
        System.out.println("[QoL] Loaded " + list.size() + " achievement effects");
        return list;
    }

    private static class Zone {
        final ServerWorld world;
        final double x, y, z;
        int ticks;

        Zone(ServerWorld world, double x, double y, double z, int ticks) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.ticks = ticks;
        }
    }
}
