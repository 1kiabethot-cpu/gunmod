package com.example.gunmod;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Універсальна зброя за даними з GunSpecs.
 * AUTO - автоматична (утримуйте ПКМ), SEMI - один постріл за клік (затвор/напівавтомат),
 * LAUNCHER - гранатомет/базука (заряджається по одній гранаті/ракеті),
 * DISPOSABLE - одноразовий Panzerfaust.
 * Shift+ПКМ - перезарядка. Патрони = смужка міцності (повна смужка = заряджено).
 */
public class GunItem extends Item {
    private final GunSpecs.Spec spec;

    public GunItem(Settings settings, GunSpecs.Spec spec) {
        super(settings);
        this.spec = spec;
    }

    public GunSpecs.Spec spec() {
        return spec;
    }

    // ---------- патрони ----------
    private int ammo(ItemStack s) {
        return Math.max(0, s.getMaxDamage() - s.getDamage());
    }

    private void setAmmo(ItemStack s, int n) {
        s.setDamage(Math.max(0, s.getMaxDamage() - n));
    }

    private int interval() {
        if (spec.rpm() <= 0) return 20;
        int t = Math.round(1200f / spec.rpm());
        return Math.max(1, Math.min(120, t));
    }

    // ---------- назва і підказка ----------
    @Override
    public Text getName(ItemStack stack) {
        boolean loaded = ammo(stack) > 0;
        return Text.literal(spec.name()).formatted(loaded ? Formatting.GREEN : Formatting.RED);
    }

    @Override
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
        int a = ammo(stack);
        int cap = spec.capacity();
        if (a > 0) {
            tooltip.add(Text.literal("● Заряджено: " + a + " / " + cap).formatted(Formatting.GREEN));
        } else if (spec.kind() == GunSpecs.Kind.DISPOSABLE) {
            tooltip.add(Text.literal("● Розряджено (одноразова, використана)").formatted(Formatting.RED));
        } else {
            tooltip.add(Text.literal("● Розряджено: 0 / " + cap).formatted(Formatting.RED));
        }
        tooltip.add(line("Калібр", spec.caliber()));
        tooltip.add(line("Країна", spec.country() + ", " + spec.years()));
        tooltip.add(line("Місткість", cap + (cap == 1 ? " постріл" : " набоїв")));
        if (spec.rpm() > 0) tooltip.add(line("Темп стрільби", spec.rpm() + " пострілів/хв"));
        tooltip.add(line("Швидкість кулі", spec.velocity() + " м/с"));
        tooltip.add(line("Дальність", spec.rangeM() + " м"));
        tooltip.add(line("Вага", spec.weight() + " кг"));
        if (spec.kind() != GunSpecs.Kind.DISPOSABLE) {
            tooltip.add(line("Перезарядка", String.format("%.1f с", spec.reloadTicks() / 20.0)));
        }
        for (String s : wrap(spec.reloadText(), 44)) tooltip.add(Text.literal(s).formatted(Formatting.GRAY));
        tooltip.add(Text.literal(" "));
        for (String s : wrap(spec.history(), 44)) tooltip.add(Text.literal(s).formatted(Formatting.DARK_GRAY));
        tooltip.add(Text.literal(" "));
        tooltip.add(Text.literal(ammoHint()).formatted(Formatting.YELLOW));
    }

    private String ammoHint() {
        return switch (spec.kind()) {
            case AUTO, SEMI -> "Shift+ПКМ - перезарядка (предмет «Магазин»)";
            case LAUNCHER -> "Shift+ПКМ - зарядити (предмет «Граната / ракета»)";
            case DISPOSABLE -> "ПКМ - постріл (одноразова)";
        };
    }

    private static Text line(String k, String v) {
        return Text.literal(k + ": ").formatted(Formatting.GRAY).append(Text.literal(v).formatted(Formatting.WHITE));
    }

    private static java.util.List<String> wrap(String s, int width) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : s.split(" ")) {
            if (cur.length() > 0 && cur.length() + 1 + w.length() > width) {
                out.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(w);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }

    // ---------- використання ----------
    @Override
    public ActionResult use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(stack)) return ActionResult.FAIL;

        boolean empty = ammo(stack) == 0;
        boolean disposable = spec.kind() == GunSpecs.Kind.DISPOSABLE;

        if (!disposable && (player.isSneaking() || (empty && spec.kind() != GunSpecs.Kind.AUTO))) {
            if (!world.isClient) {
                if (!tryReload(world, player, stack)) click(world, player, stack);
            }
            return ActionResult.FAIL;
        }
        if (empty) {
            if (!world.isClient) {
                if (disposable || !tryReload(world, player, stack)) click(world, player, stack);
            }
            return ActionResult.FAIL;
        }
        if (spec.kind() == GunSpecs.Kind.AUTO) {
            player.setCurrentHand(hand);
            return ActionResult.CONSUME;
        }
        if (!world.isClient) {
            shoot((ServerWorld) world, player, stack);
            player.getItemCooldownManager().set(stack, interval());
        }
        return ActionResult.SUCCESS;
    }

    private void click(World world, PlayerEntity player, ItemStack stack) {
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.BLOCK_DISPENSER_FAIL, SoundCategory.PLAYERS, 1f, 1.5f);
        player.sendMessage(Text.literal(ammo(stack) > 0 ? "● Заряджено: " + ammo(stack) + " / " + spec.capacity()
            : "● Розряджено - немає боєприпасів").formatted(ammo(stack) > 0 ? Formatting.GREEN : Formatting.RED), true);
    }

    private boolean tryReload(World world, PlayerEntity player, ItemStack gun) {
        int cap = spec.capacity();
        boolean launcher = spec.kind() == GunSpecs.Kind.LAUNCHER;
        if (launcher ? ammo(gun) > 0 : ammo(gun) >= cap) return false;
        Item need = launcher ? ModContent.AMMO_ROCKET : ModContent.MAGAZINE;
        boolean ok = player.isCreative();
        if (!ok) {
            for (int i = 0; i < player.getInventory().size(); i++) {
                ItemStack s = player.getInventory().getStack(i);
                if (s.isOf(need)) {
                    s.decrement(1);
                    ok = true;
                    break;
                }
            }
        }
        if (!ok) {
            player.sendMessage(Text.literal("● Розряджено - немає " + (launcher ? "гранати / ракети" : "магазина"))
                .formatted(Formatting.RED), true);
            return false;
        }
        setAmmo(gun, cap);
        player.getItemCooldownManager().set(gun, spec.reloadTicks());
        // прапорець "йде перезарядка" вмикає анімацію перезарядки в моделі
        gun.set(DataComponentTypes.CUSTOM_MODEL_DATA,
            new CustomModelDataComponent(List.of(1.0f), List.of(), List.of(), List.of()));
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.PLAYERS, 1f, 1.6f);
        player.sendMessage(Text.literal("● Перезарядка... " + String.format("%.1f с", spec.reloadTicks() / 20.0))
            .formatted(Formatting.YELLOW), true);
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (world.isClient) return;
        CustomModelDataComponent c = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (c != null && !c.floats().isEmpty()
            && !(entity instanceof PlayerEntity p && p.getItemCooldownManager().isCoolingDown(stack))) {
            stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
        }
    }

    // ---------- автоматична стрільба ----------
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
        int iv = interval();
        if (used % iv != 0) return;
        if (ammo(stack) == 0) {
            user.stopUsingItem();
            click(world, player, stack);
            return;
        }
        int shots = Math.max(1, Math.round(spec.rpm() / 1200f));
        for (int i = 0; i < shots && ammo(stack) > 0; i++) {
            shoot((ServerWorld) world, player, stack);
        }
        player.getItemCooldownManager().set(stack, iv);
    }

    // ---------- постріл ----------
    private void shoot(ServerWorld world, PlayerEntity player, ItemStack stack) {
        if (!player.isCreative()) setAmmo(stack, ammo(stack) - 1);

        Vec3d dir = player.getRotationVec(1.0f);
        if (spec.spread() > 0) {
            var r = world.getRandom();
            dir = dir.add(r.nextGaussian() * spec.spread(), r.nextGaussian() * spec.spread(),
                r.nextGaussian() * spec.spread()).normalize();
        }
        double range = Math.max(30.0, Math.min(128.0, spec.rangeM()));
        Ballistics.Hit hit = Ballistics.trace(world, player, dir, range);
        Vec3d muzzle = Ballistics.muzzle(player, dir);
        boolean heavy = spec.kind() == GunSpecs.Kind.LAUNCHER || spec.kind() == GunSpecs.Kind.DISPOSABLE;

        if (!heavy && hit.entity() != null) {
            hit.entity().timeUntilRegen = 0;
            hit.entity().damage(world, world.getDamageSources().playerAttack(player), spec.damage());
        }
        Ballistics.tracer(world, muzzle, hit.impact(), heavy ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CRIT,
            heavy ? 1.0 : 2.0);
        Ballistics.muzzleFlash(world, muzzle, dir, heavy ? 10 : (spec.weight() > 8 ? 3 : 0));
        Ballistics.impact(world, hit);

        if (heavy && spec.explosion() > 0) {
            Vec3d p = hit.impact();
            if (p.distanceTo(player.getEyePos()) > 2.5) {
                world.createExplosion(null, p.x, p.y, p.z, spec.explosion(), false, World.ExplosionSourceType.NONE);
            }
        }
        float pitch = (float) (1.9 - Math.min(spec.weight(), 40.0) / 40.0 * 1.3);
        float vol = heavy ? 2.0f : (spec.weight() > 8 ? 1.6f : 1.0f);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
            SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.PLAYERS, vol, pitch);
    }
}
