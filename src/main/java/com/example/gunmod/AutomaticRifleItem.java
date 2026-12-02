package com.example.gunmod;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public class AutomaticRifleItem extends Item {
    public static final int MAG_SIZE = 30;
    public static final int FIRE_INTERVAL = 2;
    public static final int RELOAD_TICKS = 40;
    public static final float DAMAGE = 6.0f;
    public static final double RANGE = 64.0;

    public AutomaticRifleItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(stack)) {
            return ActionResult.FAIL;
        }
        boolean empty = stack.getDamage() >= stack.getMaxDamage();
        if (player.isSneaking() || empty) {
            if (!world.isClient) {
                if (!tryReload(world, player, stack) && empty) {
                    world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BLOCK_DISPENSER_FAIL, SoundCategory.PLAYERS, 1f, 1.5f);
                }
            }
            return ActionResult.FAIL;
        }
        player.setCurrentHand(hand);
        return ActionResult.CONSUME;
    }

    private boolean tryReload(World world, PlayerEntity player, ItemStack gun) {
        if (gun.getDamage() == 0) return false;
        boolean ok = player.isCreative();
        if (!ok) {
            for (int i = 0; i < player.getInventory().size(); i++) {
                ItemStack s = player.getInventory().getStack(i);
                if (s.isOf(ModContent.MAGAZINE)) {
                    s.decrement(1);
                    ok = true;
                    break;
                }
            }
        }
        if (!ok) return false;
        gun.setDamage(0);
        player.getItemCooldownManager().set(gun, RELOAD_TICKS);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.PLAYERS, 1f, 1.6f);
        return true;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.NONE;
    }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (world.isClient || !(user instanceof PlayerEntity player)) return;
        int used = getMaxUseTime(stack, user) - remainingUseTicks;
        if (used % FIRE_INTERVAL != 0) return;

        if (stack.getDamage() >= stack.getMaxDamage()) {
            user.stopUsingItem();
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                SoundEvents.BLOCK_DISPENSER_FAIL, SoundCategory.PLAYERS, 1f, 1.5f);
            return;
        }
        shoot((ServerWorld) world, player);
        if (!player.isCreative()) {
            stack.setDamage(stack.getDamage() + 1);
        }
    }

    private void shoot(ServerWorld world, PlayerEntity player) {
        Vec3d start = player.getEyePos();
        Vec3d dir = player.getRotationVec(1.0f);
        Vec3d end = start.add(dir.multiply(RANGE));

        BlockHitResult blockHit = world.raycast(new RaycastContext(start, end,
            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        Vec3d limit = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getPos();

        Box box = player.getBoundingBox().stretch(dir.multiply(RANGE)).expand(1.0);
        EntityHitResult hit = ProjectileUtil.raycast(player, start, limit, box,
            e -> !e.isSpectator() && e.canHit(), RANGE * RANGE);

        Vec3d impact = limit;
        if (hit != null) {
            impact = hit.getPos();
            hit.getEntity().damage(world, world.getDamageSources().playerAttack(player), DAMAGE);
        }

        Vec3d muzzle = start.add(dir.multiply(1.2));
        double len = muzzle.distanceTo(impact);
        for (double d = 0; d < len; d += 2.0) {
            Vec3d p = muzzle.add(dir.multiply(d));
            world.spawnParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y - 0.1, muzzle.z, 2, 0.02, 0.02, 0.02, 0.0);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, 1.0f, 1.7f);
    }
}
