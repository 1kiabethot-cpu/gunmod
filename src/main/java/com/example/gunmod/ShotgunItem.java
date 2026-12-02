package com.example.gunmod;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Дробовик на 6 патронів. Типи патронів:
 * R (червоний) - вибуховий, G (зелений) - отруйний, F - запальний.
 * Shift+ПКМ - зарядити один патрон, ПКМ - постріл (помпа).
 */
public class ShotgunItem extends Item {
    public static final int MAG = 6;
    public static final int PELLETS = 8;
    public static final int PUMP_TICKS = 18;
    public static final int LOAD_TICKS = 8;
    public static final double RANGE = 40.0;
    public static final double SPREAD = 0.045;
    public static final float PELLET_DAMAGE = 2.5f;

    public ShotgunItem(Settings settings) {
        super(settings);
    }

    // ---------- магазин (рядок типу "RGF") ----------
    public static String getMag(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? "" : c.copyNbt().getString("mag");
    }

    private static void setMag(ItemStack s, String mag) {
        NbtCompound n = new NbtCompound();
        n.putString("mag", mag);
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
        s.setDamage(MAG - mag.length()); // смужка на іконці = скільки патронів
    }

    private static char shellType(ItemStack s) {
        if (s.isOf(ModContent.SHELL_RED)) return 'R';
        if (s.isOf(ModContent.SHELL_GREEN)) return 'G';
        if (s.isOf(ModContent.SHELL_FIRE)) return 'F';
        return 0;
    }

    private static Formatting colorOf(char c) {
        return c == 'R' ? Formatting.RED : c == 'G' ? Formatting.GREEN : Formatting.GOLD;
    }

    private static void showMag(PlayerEntity p, String mag) {
        MutableText t = Text.empty();
        for (int i = 0; i < MAG; i++) {
            if (i < mag.length()) t.append(Text.literal("● ").formatted(colorOf(mag.charAt(i))));
            else t.append(Text.literal("○ ").formatted(Formatting.DARK_GRAY));
        }
        p.sendMessage(t, true);
    }

    // ---------- використання ----------
    @Override
    public ActionResult use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(stack)) return ActionResult.FAIL;

        if (player.isSneaking()) {
            if (!world.isClient) loadOne(world, player, stack);
            return ActionResult.SUCCESS;
        }
        if (getMag(stack).isEmpty()) {
            if (!world.isClient) {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BLOCK_DISPENSER_FAIL, SoundCategory.PLAYERS, 1f, 1.5f);
                showMag(player, "");
            }
            return ActionResult.FAIL;
        }
        if (!world.isClient) fire((ServerWorld) world, player, stack);
        return ActionResult.SUCCESS;
    }

    private void loadOne(World world, PlayerEntity player, ItemStack gun) {
        String mag = getMag(gun);
        if (mag.length() >= MAG) return;

        char type = 0;
        for (int i = 0; i < player.getInventory().size() && type == 0; i++) {
            ItemStack s = player.getInventory().getStack(i);
            char c = shellType(s);
            if (c != 0) {
                type = c;
                if (!player.isCreative()) s.decrement(1);
            }
        }
        if (type == 0 && player.isCreative()) type = 'R';
        if (type == 0) {
            showMag(player, mag);
            return;
        }
        mag = mag + type;
        setMag(gun, mag);
        player.getItemCooldownManager().set(gun, LOAD_TICKS);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.PLAYERS, 0.8f, 1.9f);
        showMag(player, mag);
    }

    private void fire(ServerWorld world, PlayerEntity player, ItemStack stack) {
        String mag = getMag(stack);
        char type = mag.charAt(mag.length() - 1);
        String left = mag.substring(0, mag.length() - 1);
        if (!player.isCreative()) setMag(stack, left);
        player.getItemCooldownManager().set(stack, PUMP_TICKS);

        Vec3d base = player.getRotationVec(1.0f);
        Vec3d muzzle = Ballistics.muzzle(player, base);
        ParticleEffect trail = type == 'R' ? ParticleTypes.CRIMSON_SPORE
            : type == 'G' ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.FLAME;

        Map<Entity, Integer> hits = new HashMap<>();
        for (int i = 0; i < PELLETS; i++) {
            var r = world.getRandom();
            Vec3d d = base.add(r.nextGaussian() * SPREAD, r.nextGaussian() * SPREAD,
                r.nextGaussian() * SPREAD).normalize();
            Ballistics.Hit h = Ballistics.trace(world, player, d, RANGE);
            if (h.entity() != null) hits.merge(h.entity(), 1, Integer::sum);
            Ballistics.tracer(world, muzzle, h.impact(), trail, 3.0);
            Ballistics.impact(world, h);
        }

        DamageSource src = world.getDamageSources().playerAttack(player);
        for (Map.Entry<Entity, Integer> e : hits.entrySet()) {
            Entity target = e.getKey();
            target.timeUntilRegen = 0;
            target.damage(world, src, PELLET_DAMAGE * e.getValue());
            if (type == 'G' && target instanceof LivingEntity le) {
                le.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 120, 1));
            } else if (type == 'F') {
                target.setOnFireFor(6);
            }
        }

        if (type == 'R') {
            Ballistics.Hit center = Ballistics.trace(world, player, base, RANGE);
            Vec3d p = center.impact();
            if (p.distanceTo(player.getEyePos()) > 4.0) {
                world.createExplosion(null, p.x, p.y, p.z, 1.6f, false, World.ExplosionSourceType.NONE);
            }
        }

        Ballistics.muzzleFlash(world, muzzle, base, 4);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 1.6f, 0.6f);
        showMag(player, left);
    }
}
